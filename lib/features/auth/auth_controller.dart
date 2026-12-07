import 'package:flutter/foundation.dart';

import '../../services/api_client.dart';
import '../../services/secure_token_storage.dart';
import 'auth_models.dart';
import 'auth_repository.dart';
import 'auth_service.dart';

enum AuthStatus { initializing, unauthenticated, authenticated, unavailable }

class AuthController extends ChangeNotifier implements AuthService {
  AuthController(this._authRepository);

  final AuthRepository _authRepository;

  AuthStatus _status = AuthStatus.initializing;
  AuthUser? _user;
  bool _isDisposed = false;

  AuthStatus get status => _status;
  AuthUser? get user => _user;

  Future<void> initialize() async {
    _status = AuthStatus.initializing;
    _user = null;
    _notifyListeners();

    try {
      _setUser(await _authRepository.restoreSession());
    } on ApiException {
      _status = AuthStatus.unavailable;
      _notifyListeners();
    } on TokenStorageException {
      _status = AuthStatus.unavailable;
      _notifyListeners();
    }
  }

  @override
  Future<void> signIn({
    required String email,
    required String password,
  }) async {
    _setUser(await _authRepository.login(email: email, password: password));
  }

  @override
  Future<void> signUp({
    required String email,
    required String password,
  }) async {
    _setUser(await _authRepository.register(email: email, password: password));
  }

  @override
  Future<void> signOut() async {
    try {
      await _authRepository.logout();
    } finally {
      _user = null;
      _status = AuthStatus.unauthenticated;
      _notifyListeners();
    }
  }

  void sessionExpired() {
    _user = null;
    _status = AuthStatus.unauthenticated;
    _notifyListeners();
  }

  void _setUser(AuthUser? user) {
    _user = user;
    _status = user == null
        ? AuthStatus.unauthenticated
        : AuthStatus.authenticated;
    _notifyListeners();
  }

  void _notifyListeners() {
    if (!_isDisposed) notifyListeners();
  }

  @override
  void dispose() {
    _isDisposed = true;
    super.dispose();
  }
}
