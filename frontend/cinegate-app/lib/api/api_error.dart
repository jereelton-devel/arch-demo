/// Error answered by the platform: {"errorCode", "message"} from the services, {"code", "message"} from the ROUTER,
/// {"error", "error_description"} from the OAuth2 token endpoint. [code] is 0 when the body has none (network,
/// unexpected body).
class ApiError implements Exception {
  const ApiError({required this.status, required this.code, this.message, this.oauthError});

  final int status;
  final int code;
  final String? message;

  /// OAuth2 error (invalid_grant...) with its description in [message].
  final String? oauthError;

  /// No answer from the platform (offline, CORS refused, ROUTER down).
  static const int network = -1;

  bool get isNetwork => status == network;

  bool get needsLogin => status == 401 || code == 50013 || code == 2009;

  @override
  String toString() => 'ApiError(status: $status, code: $code, message: $message, oauthError: $oauthError)';
}
