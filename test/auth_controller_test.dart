import 'package:flutter_test/flutter_test.dart';

import 'package:paint_app/features/auth/auth_controller.dart';
import 'package:paint_app/features/auth/auth_models.dart';
import 'package:paint_app/features/auth/auth_repository.dart';
import 'package:paint_app/services/api_client.dart';

void main() {
  late _FakeAuthRepository repository;
  late AuthController controller;

  setUp(() {
    repository = _FakeAuthRepository();
    controller = AuthController(repository);
  });

  tearDown(() {
    controller.dispose();
  });

  test('restores authenticated state when the session is valid', () async {
    await controller.initialize();

    expect(controller.status, AuthStatus.authenticated);
    expect(controller.user?.email, 'user@example.com');
  });

  test(
    'shows unavailable state rather than logging out on network errors',
    () async {
      repository.restoreError = const ApiException(
        message: 'Unavailable.',
        isNetworkFailure: true,
      );

      await controller.initialize();

      expect(controller.status, AuthStatus.unavailable);
      expect(repository.logoutCalls, 0);
    },
  );

  test('sets unauthenticated state when no session is available', () async {
    repository.restoredUser = null;

    await controller.initialize();

    expect(controller.status, AuthStatus.unauthenticated);
    expect(controller.user, isNull);
  });

  test('logout clears the current user and authentication state', () async {
    await controller.initialize();

    await controller.signOut();

    expect(repository.logoutCalls, 1);
    expect(controller.status, AuthStatus.unauthenticated);
    expect(controller.user, isNull);
  });

  test(
    'expired session event returns the controller to unauthenticated state',
    () async {
      await controller.initialize();

      controller.sessionExpired();

      expect(controller.status, AuthStatus.unauthenticated);
      expect(controller.user, isNull);
    },
  );
}

class _FakeAuthRepository implements AuthRepository {
  AuthUser? restoredUser = _user;
  Object? restoreError;
  int logoutCalls = 0;

  @override
  Future<AuthUser> getCurrentUser() async => _user;

  @override
  Future<AuthUser> login({
    required String email,
    required String password,
  }) async => _user;

  @override
  Future<AuthUser> register({
    required String email,
    required String password,
  }) async => _user;

  @override
  Future<void> logout() async {
    logoutCalls++;
  }

  @override
  Future<AuthUser?> restoreSession() async {
    if (restoreError case final error?) throw error;
    return restoredUser;
  }
}

final _user = AuthUser(
  id: 'd5960c28-4aeb-48b0-b8bf-80d2bffaf4ac',
  email: 'user@example.com',
  createdAt: DateTime.utc(2026, 12, 7),
);
