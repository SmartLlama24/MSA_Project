// ignore_for_file: prefer_initializing_formals

import 'dart:typed_data';

import 'package:dio/dio.dart';

import '../app/backend_config.dart';
import '../features/auth/auth_models.dart';
import 'secure_token_storage.dart';

class ApiException implements Exception {
  const ApiException({
    required this.message,
    this.statusCode,
    this.isNetworkFailure = false,
  });

  final String message;
  final int? statusCode;
  final bool isNetworkFailure;

  @override
  String toString() => message;
}

abstract interface class ApiClient {
  Future<Map<String, dynamic>> getJson(
    String path, {
    bool authenticated = false,
  });

  Future<List<Map<String, dynamic>>> getListJson(
    String path, {
    bool authenticated = false,
  });

  Future<Uint8List> getBytes(
    String path, {
    bool authenticated = false,
  });

  Future<Map<String, dynamic>> postJson(
    String path, {
    required Map<String, Object?> body,
    bool authenticated = false,
  });

  Future<Map<String, dynamic>> putJson(
    String path, {
    required Map<String, Object?> body,
    bool authenticated = false,
  });

  Future<Map<String, dynamic>> postMultipart(
    String path, {
    required Uint8List bytes,
    required String filename,
    bool authenticated = false,
  });

  Future<Map<String, dynamic>> putMultipart(
    String path, {
    required Uint8List bytes,
    required String filename,
    bool authenticated = false,
  });

  Future<void> deleteJson(
    String path, {
    bool authenticated = false,
  });
}

class DioApiClient implements ApiClient {
  DioApiClient({
    required TokenStorage tokenStorage,
    String? baseUrl,
    Dio? dio,
    void Function()? onSessionExpired,
  }) : _tokenStorage = tokenStorage,
       _onSessionExpired = onSessionExpired,
       _dio =
           dio ??
           Dio(
             BaseOptions(
               baseUrl: baseUrl ?? BackendConfig.baseUrl,
               connectTimeout: const Duration(seconds: 10),
               receiveTimeout: const Duration(seconds: 15),
               contentType: Headers.jsonContentType,
               headers: const {'Accept': Headers.jsonContentType},
             ),
           );

  final TokenStorage _tokenStorage;
  final void Function()? _onSessionExpired;
  final Dio _dio;
  Future<void>? _refreshFuture;

  @override
  Future<Map<String, dynamic>> getJson(
    String path, {
    bool authenticated = false,
  }) async => _asJsonObject(
    await _send('GET', path, authenticated: authenticated),
  );

  @override
  Future<List<Map<String, dynamic>>> getListJson(
    String path, {
    bool authenticated = false,
  }) async => _asJsonList(
    await _send('GET', path, authenticated: authenticated),
  );

  @override
  Future<Uint8List> getBytes(
    String path, {
    bool authenticated = false,
  }) async => _asBytes(
    await _send(
      'GET',
      path,
      authenticated: authenticated,
      responseType: ResponseType.bytes,
    ),
  );

  @override
  Future<Map<String, dynamic>> postJson(
    String path, {
    required Map<String, Object?> body,
    bool authenticated = false,
  }) async => _asJsonObject(
    await _send(
      'POST',
      path,
      bodyBuilder: () => body,
      authenticated: authenticated,
    ),
  );

  @override
  Future<Map<String, dynamic>> putJson(
    String path, {
    required Map<String, Object?> body,
    bool authenticated = false,
  }) async => _asJsonObject(
    await _send(
      'PUT',
      path,
      bodyBuilder: () => body,
      authenticated: authenticated,
    ),
  );

  @override
  Future<Map<String, dynamic>> postMultipart(
    String path, {
    required Uint8List bytes,
    required String filename,
    bool authenticated = false,
  }) async => _asJsonObject(
    await _send(
      'POST',
      path,
      bodyBuilder: () => _multipartBody(bytes, filename),
      authenticated: authenticated,
    ),
  );

  @override
  Future<Map<String, dynamic>> putMultipart(
    String path, {
    required Uint8List bytes,
    required String filename,
    bool authenticated = false,
  }) async => _asJsonObject(
    await _send(
      'PUT',
      path,
      bodyBuilder: () => _multipartBody(bytes, filename),
      authenticated: authenticated,
    ),
  );

  @override
  Future<void> deleteJson(
    String path, {
    bool authenticated = false,
  }) async {
    await _send('DELETE', path, authenticated: authenticated);
  }

  Future<Object?> _send(
    String method,
    String path, {
    Object? Function()? bodyBuilder,
    required bool authenticated,
    bool mayRefresh = true,
    ResponseType? responseType,
  }) async {
    final accessToken = authenticated
        ? await _tokenStorage.readAccessToken()
        : null;
    final headers = <String, Object>{};
    if (accessToken != null && accessToken.isNotEmpty) {
      headers['Authorization'] = 'Bearer $accessToken';
    }

    try {
      final response = await _dio.request<Object?>(
        path,
        data: bodyBuilder?.call(),
        options: Options(
          method: method,
          headers: headers,
          responseType: responseType,
        ),
      );
      if (response.statusCode == 204) return <String, dynamic>{};
      return response.data;
    } on DioException catch (error) {
      if (authenticated &&
          mayRefresh &&
          error.response?.statusCode == 401) {
        await _refreshAfterUnauthorized(accessToken);
        return _send(
          method,
          path,
          bodyBuilder: bodyBuilder,
          authenticated: authenticated,
          mayRefresh: false,
          responseType: responseType,
        );
      }
      throw _toApiException(error);
    }
  }

  Future<void> _refreshAfterUnauthorized(String? accessTokenUsed) async {
    final latestAccessToken = await _tokenStorage.readAccessToken();
    if (latestAccessToken != null &&
        latestAccessToken.isNotEmpty &&
        latestAccessToken != accessTokenUsed) {
      return;
    }

    final activeRefresh = _refreshFuture;
    if (activeRefresh != null) {
      await activeRefresh;
      return;
    }

    final refresh = _refreshTokens();
    _refreshFuture = refresh;
    try {
      await refresh;
    } finally {
      if (identical(_refreshFuture, refresh)) _refreshFuture = null;
    }
  }

  Future<void> _refreshTokens() async {
    final refreshToken = await _tokenStorage.readRefreshToken();
    if (refreshToken == null || refreshToken.isEmpty) {
      await _tokenStorage.deleteTokens();
      _onSessionExpired?.call();
      throw const ApiException(
        statusCode: 401,
        message: 'Your session has expired. Please sign in again.',
      );
    }

    late final Map<String, dynamic> responseJson;
    try {
      final response = await _dio.post<Object?>(
        '/api/auth/refresh',
        data: {'refreshToken': refreshToken},
      );
      responseJson = _asJsonObject(response.data);
    } on DioException catch (error) {
      final exception = _toApiException(error);
      if (error.response?.statusCode == 401) {
        await _tokenStorage.deleteTokens();
        _onSessionExpired?.call();
      }
      throw exception;
    }

    late final AuthSession session;
    try {
      session = AuthSession.fromJson(responseJson);
    } on FormatException {
      throw const ApiException(
        message: 'The server returned an unexpected refresh response.',
      );
    }
    await _tokenStorage.writeTokens(
      accessToken: session.accessToken,
      refreshToken: session.refreshToken,
    );
  }

  Map<String, dynamic> _asJsonObject(Object? data) {
    if (data is Map<String, dynamic>) return data;
    if (data is Map) return Map<String, dynamic>.from(data);
    throw const ApiException(message: 'The server returned an unexpected response.');
  }

  Uint8List _asBytes(Object? data) {
    if (data is Uint8List) return data;
    if (data is List<int>) return Uint8List.fromList(data);
    throw const ApiException(message: 'The server returned an unexpected image response.');
  }

  FormData _multipartBody(Uint8List bytes, String filename) => FormData.fromMap({
    'file': MultipartFile.fromBytes(bytes, filename: filename),
  });

  List<Map<String, dynamic>> _asJsonList(Object? data) {
    if (data is! List) {
      throw const ApiException(message: 'The server returned an unexpected response.');
    }
    return data.map((item) {
      if (item is Map<String, dynamic>) return item;
      if (item is Map) return Map<String, dynamic>.from(item);
      throw const ApiException(message: 'The server returned an unexpected response.');
    }).toList();
  }

  ApiException _toApiException(DioException error) {
    final statusCode = error.response?.statusCode;
    if (statusCode == null) {
      return const ApiException(
        message: 'Could not connect to the server. Check your connection and try again.',
        isNetworkFailure: true,
      );
    }
    if (statusCode == 401) {
      return const ApiException(
        statusCode: 401,
        message: 'Email or password is incorrect, or the session has expired.',
      );
    }
    if (statusCode == 409) {
      return const ApiException(
        statusCode: 409,
        message: 'An account with this email already exists. Try signing in.',
      );
    }

    final responseMessage = _safeResponseMessage(error.response?.data);
    if (statusCode == 400 && responseMessage != null) {
      return ApiException(statusCode: statusCode, message: responseMessage);
    }
    if (statusCode >= 500) {
      return ApiException(
        statusCode: statusCode,
        message: 'The server is temporarily unavailable. Please try again.',
      );
    }
    return ApiException(
      statusCode: statusCode,
      message: responseMessage ?? 'The request could not be completed.',
    );
  }

  String? _safeResponseMessage(Object? data) {
    if (data is! Map) return null;
    for (final key in const ['detail', 'message', 'error']) {
      final value = data[key];
      if (value is String && value.trim().isNotEmpty) return value.trim();
    }
    return null;
  }
}
