import 'package:flutter_test/flutter_test.dart';

import 'package:paint_app/app/backend_config.dart';

void main() {
  group('BackendConfig.resolveBaseUrl', () {
    test('defaults to the Android emulator backend outside release mode', () {
      expect(
        BackendConfig.resolveBaseUrl('', releaseMode: false),
        'http://10.0.2.2:8080',
      );
    });

    test('uses a configured URL in debug mode', () {
      expect(
        BackendConfig.resolveBaseUrl(
          'http://10.0.2.2:8080',
          releaseMode: false,
        ),
        'http://10.0.2.2:8080',
      );
    });

    test('accepts HTTPS URLs in release mode', () {
      expect(
        BackendConfig.resolveBaseUrl(
          'https://warpaint-api.example.com',
          releaseMode: true,
        ),
        'https://warpaint-api.example.com',
      );
    });

    test('rejects a missing URL in release mode', () {
      expect(
        () => BackendConfig.resolveBaseUrl('', releaseMode: true),
        throwsStateError,
      );
    });

    test('rejects non-HTTPS and credential-bearing release URLs', () {
      expect(
        () => BackendConfig.resolveBaseUrl(
          'http://api.example.com',
          releaseMode: true,
        ),
        throwsStateError,
      );
      expect(
        () => BackendConfig.resolveBaseUrl(
          'https://user:password@api.example.com',
          releaseMode: true,
        ),
        throwsStateError,
      );
    });
  });
}
