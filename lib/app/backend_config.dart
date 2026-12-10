import 'package:flutter/foundation.dart';

abstract final class BackendConfig {
  static const _configuredBaseUrl = String.fromEnvironment('API_BASE_URL');
  static const _localDevelopmentBaseUrl = 'http://10.0.2.2:8080';

  static String get baseUrl =>
      resolveBaseUrl(_configuredBaseUrl, releaseMode: kReleaseMode);

  @visibleForTesting
  static String resolveBaseUrl(
    String configuredBaseUrl, {
    required bool releaseMode,
  }) {
    final baseUrl = configuredBaseUrl.trim();
    if (baseUrl.isEmpty) {
      if (releaseMode) {
        throw StateError('Release builds require an HTTPS API_BASE_URL.');
      }
      return _localDevelopmentBaseUrl;
    }

    final uri = Uri.tryParse(baseUrl);
    if (uri == null ||
        !uri.hasAuthority ||
        uri.host.isEmpty ||
        uri.userInfo.isNotEmpty) {
      throw StateError(
        'API_BASE_URL must be an absolute URL without credentials.',
      );
    }
    if (releaseMode && uri.scheme.toLowerCase() != 'https') {
      throw StateError('Release builds require an HTTPS API_BASE_URL.');
    }
    return baseUrl;
  }
}
