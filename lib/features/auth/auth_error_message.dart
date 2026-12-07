import 'dart:async';

import '../../services/api_client.dart';
import '../../services/secure_token_storage.dart';

String authErrorMessage(Object error) {
  if ((error is ApiException && error.isNetworkFailure) ||
      error is TimeoutException) {
    return 'Could not connect. Check your internet connection and try again.';
  }

  if (error is ApiException) {
    if (error.statusCode == 409) {
      return 'An account with this email already exists. Try signing in.';
    }
    if (error.statusCode == 401) {
      return 'Email or password is incorrect.';
    }
    if (error.statusCode == 400) return error.message;
    return 'We could not reach the service. Please try again.';
  }

  if (error is TokenStorageException) {
    return 'Could not access your saved session. Please try again.';
  }
  return 'We could not complete that request. Check your details and try again.';
}
