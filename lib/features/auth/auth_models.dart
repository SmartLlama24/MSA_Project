class AuthUser {
  const AuthUser({
    required this.id,
    required this.email,
    required this.createdAt,
  });

  final String id;
  final String email;
  final DateTime createdAt;

  factory AuthUser.fromJson(Map<String, dynamic> json) {
    final id = json['id'];
    final email = json['email'];
    final createdAt = json['createdAt'];
    if (id is! String || email is! String || createdAt is! String) {
      throw const FormatException('Invalid user response.');
    }
    return AuthUser(
      id: id,
      email: email,
      createdAt: DateTime.parse(createdAt),
    );
  }
}

class AuthSession {
  const AuthSession({
    required this.accessToken,
    required this.refreshToken,
    required this.user,
    this.expiresIn,
    this.accessTokenExpiresAt,
  });

  final String accessToken;
  final String refreshToken;
  final int? expiresIn;
  final DateTime? accessTokenExpiresAt;
  final AuthUser user;

  factory AuthSession.fromJson(Map<String, dynamic> json) {
    final accessToken = json['accessToken'] ?? json['token'];
    final refreshToken = json['refreshToken'];
    final userJson = json['user'];
    final expiresIn = json['expiresIn'];
    final expiresAt = json['accessTokenExpiresAt'];
    if (accessToken is! String ||
        accessToken.isEmpty ||
        refreshToken is! String ||
        refreshToken.isEmpty ||
        userJson is! Map ||
        (expiresIn != null && expiresIn is! num) ||
        (expiresAt != null && expiresAt is! String)) {
      throw const FormatException('Invalid authentication response.');
    }
    return AuthSession(
      accessToken: accessToken,
      refreshToken: refreshToken,
      expiresIn: expiresIn?.toInt(),
      accessTokenExpiresAt: expiresAt == null
          ? null
          : DateTime.parse(expiresAt as String),
      user: AuthUser.fromJson(Map<String, dynamic>.from(userJson)),
    );
  }
}
