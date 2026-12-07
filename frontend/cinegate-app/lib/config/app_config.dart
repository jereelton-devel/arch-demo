/// Settings of the app, given at build/run time with --dart-define (demonstration defaults; spec 014).
class AppConfig {
  const AppConfig({
    required this.apiBaseUrl,
    required this.accessCode,
    required this.clientId,
    required this.clientSecret,
    this.rulesCode = 'XYZ12345',
  });

  /// CINEGATE-ROUTER (the only backend address the app knows).
  final String apiBaseUrl;

  /// Access-Code of the customer app (APP-WEB).
  final String accessCode;

  /// OAuth2 client of the customer app (public client of a browser app: demonstration secret, spec 014 D4).
  final String clientId;
  final String clientSecret;

  /// Rules code of the postal code lookup (RULES checks it; the lookup is an anonymous route of APP-WEB, spec 014 D3).
  final String rulesCode;

  static const String apiPrefix = '/huntercodexs/api/v1/cinegate';

  factory AppConfig.fromEnvironment() => const AppConfig(
        apiBaseUrl: String.fromEnvironment('API_BASE_URL', defaultValue: 'http://localhost:33001'),
        accessCode: String.fromEnvironment('APP_ACCESS_CODE', defaultValue: 'APP-WEB'),
        clientId: String.fromEnvironment('APP_CLIENT_ID', defaultValue: 'cinegate_customer_app'),
        clientSecret: String.fromEnvironment('APP_CLIENT_SECRET',
            defaultValue: '11111111-2222-3333-4444-999999999999'),
        rulesCode: String.fromEnvironment('APP_RULES_CODE', defaultValue: 'XYZ12345'),
      );
}
