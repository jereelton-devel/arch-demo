import 'dart:convert';

import 'package:flutter/foundation.dart';
import 'package:http/http.dart' as http;

import '../api/api_client.dart';
import '../api/api_error.dart';
import '../config/app_config.dart';
import 'token_store.dart';

/// OAuth2 session of the customer app (spec 015): an anonymous token (client_credentials) for the public routes and,
/// after the login (password grant), the customer token renewed by the refresh token.
class Session extends ChangeNotifier {
  Session({required this.config, required this.store, http.Client? httpClient, DateTime Function()? clock})
      : client = httpClient ?? http.Client(),
        _now = clock ?? DateTime.now;

  final AppConfig config;
  final TokenStore store;
  final http.Client client;
  final DateTime Function() _now;

  String? _anonymousToken;
  String? _customerToken;
  String? _refreshToken;
  String? _email;

  bool get isLoggedIn => _customerToken != null;

  String? get email => _email;

  /// Reads the customer tokens kept by the browser.
  Future<void> restore() async {
    final values = await store.read();
    _customerToken = values['access'];
    _refreshToken = values['refresh'];
    _email = values['email'];
    if (_customerToken != null) notifyListeners();
  }

  /// Token for the next call: the customer one when logged in, else an anonymous one.
  Future<String?> accessToken() async {
    if (_customerToken != null) return _customerToken;
    return _anonymousToken ??= await _requestAnonymous();
  }

  /// Called after a 401: refreshes the customer token (a failed refresh ends the session) or gets a new anonymous one.
  Future<String?> renew() async {
    if (_customerToken != null) {
      if (_refreshToken == null) {
        await logout();
        return null;
      }
      try {
        final json = await _token({'grant_type': 'refresh_token', 'refresh_token': _refreshToken!});
        await _keep(json, _email);
        return _customerToken;
      } on ApiError {
        await logout();
        return null;
      }
    }
    _anonymousToken = null;
    return _anonymousToken = await _requestAnonymous();
  }

  Future<void> login(String email, String password) async {
    final json = await _token({'grant_type': 'password', 'username': email.trim(), 'password': password});
    await _keep(json, email.trim());
  }

  Future<void> logout() async {
    _customerToken = null;
    _refreshToken = null;
    _email = null;
    await store.clear();
    notifyListeners();
  }

  Future<void> _keep(Map<String, dynamic> json, String? email) async {
    _customerToken = json['access_token'] as String;
    _refreshToken = json['refresh_token'] as String? ?? _refreshToken;
    _email = email;
    await store.write({
      'access': _customerToken!,
      if (_refreshToken != null) 'refresh': _refreshToken!,
      if (email != null) 'email': email,
      'since': _now().toUtc().toIso8601String(),
    });
    notifyListeners();
  }

  Future<String?> _requestAnonymous() async {
    final json = await _token({'grant_type': 'client_credentials'});
    return json['access_token'] as String?;
  }

  Future<Map<String, dynamic>> _token(Map<String, String> form) async {
    final basic = base64Encode(utf8.encode('${config.clientId}:${config.clientSecret}'));
    final uri = Uri.parse('${config.apiBaseUrl}${AppConfig.apiPrefix}/oauth/token');
    final http.Response response;
    try {
      response = await client.post(uri, headers: {'Authorization': 'Basic $basic'}, body: form);
    } on Exception catch (e) {
      throw ApiError(status: ApiError.network, code: 0, message: e.toString());
    }
    return ApiClient.decode(response) as Map<String, dynamic>;
  }
}
