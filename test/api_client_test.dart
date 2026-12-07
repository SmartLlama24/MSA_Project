import 'dart:typed_data';

import 'package:dio/dio.dart';
import 'package:flutter_test/flutter_test.dart';

import 'package:paint_app/services/api_client.dart';
import 'package:paint_app/services/secure_token_storage.dart';

void main() {
  test('sends authenticated binary image requests and multipart uploads', () async {
    final storage = _MemoryTokenStorage()
      ..accessToken = 'image-access-token'
      ..refreshToken = 'image-refresh-token';
    final requests = <RequestOptions>[];
    final dio = Dio(BaseOptions(baseUrl: 'http://localhost:8080'));
    dio.interceptors.add(
      InterceptorsWrapper(
        onRequest: (options, handler) {
          requests.add(options);
          handler.resolve(
            Response<Object?>(
              requestOptions: options,
              data: options.responseType == ResponseType.bytes
                  ? Uint8List.fromList([0x89, 0x50, 0x4E, 0x47])
                  : {'id': 'photo-1'},
              statusCode: 200,
            ),
          );
        },
      ),
    );
    final client = DioApiClient(tokenStorage: storage, dio: dio);

    expect(
      await client.getBytes(
        '/api/projects/project-1/cover',
        authenticated: true,
      ),
      Uint8List.fromList([0x89, 0x50, 0x4E, 0x47]),
    );
    await client.postMultipart(
      '/api/projects/project-1/photos',
      bytes: Uint8List.fromList([1, 2, 3]),
      filename: 'reference.png',
      authenticated: true,
    );

    expect(requests, hasLength(2));
    expect(
      requests[0].headers['Authorization'],
      'Bearer image-access-token',
    );
    expect(requests[0].responseType, ResponseType.bytes);
    expect(
      requests[1].headers['Authorization'],
      'Bearer image-access-token',
    );
    expect(requests[1].data, isA<FormData>());
    expect(requests[1].data.files.single.key, 'file');
    expect(requests[1].data.files.single.value.filename, 'reference.png');
  });

  test('adds a stored bearer token to authenticated requests only', () async {
    final storage = _MemoryTokenStorage()
      ..accessToken = 'private-test-token'
      ..refreshToken = 'private-test-refresh-token';
    RequestOptions? capturedRequest;
    final dio = Dio(BaseOptions(baseUrl: 'http://localhost:8080'));
    dio.interceptors.add(
      InterceptorsWrapper(
        onRequest: (options, handler) {
          capturedRequest = options;
          handler.resolve(
            Response<Object?>(
              requestOptions: options,
              data: {'ok': true},
              statusCode: 200,
            ),
          );
        },
      ),
    );
    final client = DioApiClient(tokenStorage: storage, dio: dio);

    await client.getJson('/api/user/me', authenticated: true);
    expect(
      capturedRequest?.headers['Authorization'],
      'Bearer private-test-token',
    );

    await client.postJson('/api/auth/login', body: const {});
    expect(capturedRequest?.headers.containsKey('Authorization'), isFalse);
  });

  test('supports JSON list reads and authenticated ownership mutations', () async {
    final storage = _MemoryTokenStorage()
      ..accessToken = 'collection-access-token'
      ..refreshToken = 'collection-refresh-token';
    final requests = <RequestOptions>[];
    final dio = Dio(BaseOptions(baseUrl: 'http://localhost:8080'));
    dio.interceptors.add(
      InterceptorsWrapper(
        onRequest: (options, handler) {
          requests.add(options);
          final isDelete = options.method == 'DELETE';
          handler.resolve(
            Response<Object?>(
              requestOptions: options,
              data: switch (options.method) {
                'GET' => [
                  {'id': 'paint-1'},
                ],
                'PUT' => {'status': 'OWNED'},
                _ => null,
              },
              statusCode: isDelete ? 204 : 200,
            ),
          );
        },
      ),
    );
    final client = DioApiClient(tokenStorage: storage, dio: dio);

    expect(await client.getListJson('/api/paints'), [
      {'id': 'paint-1'},
    ]);
    expect(
      await client.putJson(
        '/api/user/paints/paint-1',
        body: const {'status': 'OWNED'},
        authenticated: true,
      ),
      {'status': 'OWNED'},
    );
    await client.deleteJson(
      '/api/user/paints/paint-1',
      authenticated: true,
    );

    expect(requests[0].headers['Authorization'], isNull);
    expect(
      requests[1].headers['Authorization'],
      'Bearer collection-access-token',
    );
    expect(requests[1].data, {'status': 'OWNED'});
    expect(
      requests[2].headers['Authorization'],
      'Bearer collection-access-token',
    );
  });

  test(
    'refreshes an expired access token and retries the original request',
    () async {
      final storage = _MemoryTokenStorage()
        ..accessToken = 'expired-access-token'
        ..refreshToken = 'current-refresh-token';
      var refreshRequests = 0;
      var protectedRequests = 0;
      final dio = Dio(BaseOptions(baseUrl: 'http://localhost:8080'));
      dio.interceptors.add(
        InterceptorsWrapper(
          onRequest: (options, handler) {
            if (options.path == '/api/auth/refresh') {
              refreshRequests++;
              handler.resolve(
                Response<Object?>(
                  requestOptions: options,
                  data: _refreshedSession,
                  statusCode: 200,
                ),
              );
              return;
            }

            protectedRequests++;
            if (options.headers['Authorization'] ==
                'Bearer expired-access-token') {
              handler.reject(_unauthorized(options));
            } else {
              handler.resolve(
                Response<Object?>(
                  requestOptions: options,
                  data: {'ok': true},
                  statusCode: 200,
                ),
              );
            }
          },
        ),
      );
      final client = DioApiClient(tokenStorage: storage, dio: dio);

      final result = await client.getJson('/api/user/me', authenticated: true);

      expect(result, {'ok': true});
      expect(refreshRequests, 1);
      expect(protectedRequests, 2);
      expect(storage.accessToken, 'renewed-access-token');
      expect(storage.refreshToken, 'renewed-refresh-token');
    },
  );

  test(
    'coalesces simultaneous 401 responses into a single token refresh',
    () async {
      final storage = _MemoryTokenStorage()
        ..accessToken = 'expired-access-token'
        ..refreshToken = 'current-refresh-token';
      var refreshRequests = 0;
      final dio = Dio(BaseOptions(baseUrl: 'http://localhost:8080'));
      dio.interceptors.add(
        InterceptorsWrapper(
          onRequest: (options, handler) {
            if (options.path == '/api/auth/refresh') {
              refreshRequests++;
              handler.resolve(
                Response<Object?>(
                  requestOptions: options,
                  data: _refreshedSession,
                  statusCode: 200,
                ),
              );
            } else if (options.headers['Authorization'] ==
                'Bearer expired-access-token') {
              handler.reject(_unauthorized(options));
            } else {
              handler.resolve(
                Response<Object?>(
                  requestOptions: options,
                  data: {'ok': true},
                  statusCode: 200,
                ),
              );
            }
          },
        ),
      );
      final client = DioApiClient(tokenStorage: storage, dio: dio);

      final results = await Future.wait([
        client.getJson('/api/user/me', authenticated: true),
        client.getJson('/api/user/me', authenticated: true),
      ]);

      expect(results, everyElement({'ok': true}));
      expect(refreshRequests, 1);
      expect(storage.accessToken, 'renewed-access-token');
    },
  );

  test(
    'preserves both tokens when refreshing fails due to a network error',
    () async {
      final storage = _MemoryTokenStorage()
        ..accessToken = 'expired-access-token'
        ..refreshToken = 'current-refresh-token';
      final dio = Dio(BaseOptions(baseUrl: 'http://localhost:8080'));
      dio.interceptors.add(
        InterceptorsWrapper(
          onRequest: (options, handler) {
            if (options.path == '/api/auth/refresh') {
              handler.reject(
                DioException(
                  requestOptions: options,
                  type: DioExceptionType.connectionError,
                  error: Exception('offline'),
                ),
              );
            } else {
              handler.reject(_unauthorized(options));
            }
          },
        ),
      );
      final client = DioApiClient(tokenStorage: storage, dio: dio);

      await expectLater(
        client.getJson('/api/user/me', authenticated: true),
        throwsA(
          isA<ApiException>().having(
            (error) => error.isNetworkFailure,
            'network failure',
            isTrue,
          ),
        ),
      );
      expect(storage.accessToken, 'expired-access-token');
      expect(storage.refreshToken, 'current-refresh-token');
    },
  );

  test('clears both tokens when the refresh token is rejected', () async {
    final storage = _MemoryTokenStorage()
      ..accessToken = 'expired-access-token'
      ..refreshToken = 'revoked-refresh-token';
    var sessionExpiredCalls = 0;
    final dio = Dio(BaseOptions(baseUrl: 'http://localhost:8080'));
    dio.interceptors.add(
      InterceptorsWrapper(
        onRequest: (options, handler) {
          handler.reject(_unauthorized(options));
        },
      ),
    );
    final client = DioApiClient(
      tokenStorage: storage,
      dio: dio,
      onSessionExpired: () => sessionExpiredCalls++,
    );

    await expectLater(
      client.getJson('/api/user/me', authenticated: true),
      throwsA(
        isA<ApiException>().having((error) => error.statusCode, 'status', 401),
      ),
    );
    expect(storage.accessToken, isNull);
    expect(storage.refreshToken, isNull);
    expect(sessionExpiredCalls, 1);
  });

  test('accepts the no-content response from logout', () async {
    final storage = _MemoryTokenStorage()
      ..accessToken = 'access-token'
      ..refreshToken = 'refresh-token';
    final dio = Dio(BaseOptions(baseUrl: 'http://localhost:8080'));
    dio.interceptors.add(
      InterceptorsWrapper(
        onRequest: (options, handler) {
          handler.resolve(
            Response<Object?>(
              requestOptions: options,
              statusCode: 204,
            ),
          );
        },
      ),
    );
    final client = DioApiClient(tokenStorage: storage, dio: dio);

    expect(
      await client.postJson('/api/auth/logout', body: const {}),
      isEmpty,
    );
  });
}

const _refreshedSession = {
  'accessToken': 'renewed-access-token',
  'refreshToken': 'renewed-refresh-token',
  'expiresIn': 900,
  'accessTokenExpiresAt': '2026-12-07T12:15:00Z',
  'user': {
    'id': 'd5960c28-4aeb-48b0-b8bf-80d2bffaf4ac',
    'email': 'user@example.com',
    'createdAt': '2026-12-07T12:00:00Z',
  },
};

DioException _unauthorized(RequestOptions options) {
  return DioException(
    requestOptions: options,
    response: Response<Object?>(
      requestOptions: options,
      statusCode: 401,
      data: {'error': 'Unauthorized.'},
    ),
  );
}

class _MemoryTokenStorage implements TokenStorage {
  String? accessToken;
  String? refreshToken;

  @override
  Future<String?> readAccessToken() async => accessToken;

  @override
  Future<String?> readRefreshToken() async => refreshToken;

  @override
  Future<void> writeTokens({
    required String accessToken,
    required String refreshToken,
  }) async {
    this.accessToken = accessToken;
    this.refreshToken = refreshToken;
  }

  @override
  Future<void> deleteTokens() async {
    accessToken = null;
    refreshToken = null;
  }
}
