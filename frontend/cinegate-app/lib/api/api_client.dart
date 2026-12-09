import 'dart:convert';

import 'package:http/http.dart' as http;

import '../config/app_config.dart';
import '../session/session.dart';
import 'api_error.dart';

/// HTTP client of the platform: every call goes to the ROUTER with the Access-Code and the bearer token of the
/// session. A 401 renews the token once (refresh token of the customer, or a new anonymous token) and repeats the call.
class ApiClient {
  ApiClient({required this.config, required this.session, http.Client? httpClient})
      : client = httpClient ?? session.client;

  final AppConfig config;
  final Session session;
  final http.Client client;

  Uri uri(String path, [Map<String, String>? query]) =>
      Uri.parse('${config.apiBaseUrl}${AppConfig.apiPrefix}$path').replace(queryParameters: query);

  Future<dynamic> get(String path, {Map<String, String>? query}) => send('GET', path, query: query);

  Future<dynamic> post(String path, {Object? body, Map<String, String>? headers}) =>
      send('POST', path, body: body, headers: headers);

  Future<dynamic> put(String path, {Object? body}) => send('PUT', path, body: body);

  Future<dynamic> send(String method, String path,
          {Object? body, Map<String, String>? headers, Map<String, String>? query}) async =>
      decode(await exchange(method, path, body: body, headers: headers, query: query));

  /// GET with the response headers (spec 036: X-Total-Count and X-Page of a paginated list). Header names in
  /// lower case.
  Future<(dynamic, Map<String, String>)> getWithHeaders(String path, {Map<String, String>? query}) async {
    final response = await exchange('GET', path, query: query);
    return (decode(response), response.headers);
  }

  /// The call, renewing the token once on a 401.
  Future<http.Response> exchange(String method, String path,
      {Object? body, Map<String, String>? headers, Map<String, String>? query}) async {
    var token = await session.accessToken();
    var response = await _send(method, path, token, body, headers, query);
    if (response.statusCode == 401) {
      token = await session.renew();
      if (token != null) {
        response = await _send(method, path, token, body, headers, query);
      }
    }
    return response;
  }

  Future<http.Response> _send(String method, String path, String? token, Object? body, Map<String, String>? headers,
      Map<String, String>? query) async {
    final request = http.Request(method, uri(path, query));
    request.headers['Access-Code'] = config.accessCode;
    request.headers['Accept'] = 'application/json';
    if (token != null) request.headers['Authorization'] = 'Bearer $token';
    if (headers != null) request.headers.addAll(headers);
    if (body != null) {
      request.headers['Content-Type'] = 'application/json';
      request.body = jsonEncode(body);
    }
    try {
      return await http.Response.fromStream(await client.send(request));
    } on Exception catch (e) {
      throw ApiError(status: ApiError.network, code: 0, message: e.toString());
    }
  }

  /// 2xx: the decoded body (null when empty); otherwise an [ApiError].
  static dynamic decode(http.Response response) {
    final text = utf8.decode(response.bodyBytes);
    dynamic json;
    if (text.isNotEmpty) {
      try {
        json = jsonDecode(text);
      } on FormatException {
        json = null;
      }
    }
    if (response.statusCode >= 200 && response.statusCode < 300) {
      return json;
    }
    throw errorOf(response.statusCode, json);
  }

  static ApiError errorOf(int status, dynamic json) {
    if (json is Map<String, dynamic>) {
      final code = json['errorCode'] ?? json['code'];
      return ApiError(
        status: status,
        code: code is int ? code : int.tryParse('$code') ?? 0,
        message: (json['message'] ?? json['error_description']) as String?,
        oauthError: json['error'] as String?,
      );
    }
    return ApiError(status: status, code: 0);
  }
}
