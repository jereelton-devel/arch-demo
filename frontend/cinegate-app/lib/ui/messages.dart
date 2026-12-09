import '../l10n_gen.dart';
import '../api/api_error.dart';

/// Customer messages for the platform answers (texts in the ARB, never fixed in Dart).
String errorMessage(AppLocalizations l, Object error) {
  if (error is! ApiError) return l.error_generic('0');
  if (error.isNetwork) return l.error_network;
  if (error.oauthError != null) return loginErrorMessage(l, error);
  return switch (error.code) {
    2000 => l.error_2000,
    2002 => l.error_2002,
    2003 => l.error_2003,
    2004 => l.error_2004,
    2005 => l.error_2005,
    2006 => l.error_2006,
    2007 => l.error_2007,
    2008 => l.error_2008,
    2010 => l.error_2010,
    2012 => l.error_2012,
    2013 => l.error_2013,
    2014 => l.error_2014,
    2015 => l.error_2015,
    2016 => l.error_2016,
    5000 => l.error_5000,
    5001 => l.error_5001,
    5002 => l.error_5002,
    5003 => l.error_5003,
    5004 => l.error_5004,
    5005 => l.error_5005,
    5006 => l.error_5006,
    5007 => l.error_5007,
    5008 => l.error_5008,
    5009 => l.error_5009,
    5010 => l.error_5010,
    5013 => l.error_5013,
    5014 => l.error_5014,
    5015 => l.error_5015,
    5016 => l.error_5016,
    5019 => l.error_5019,
    5020 => l.error_5020,
    5021 => l.error_5021,
    5025 => l.error_5025,
    5026 => l.error_5026,
    5027 => l.error_5027,
    5028 => l.error_5028,
    50009 => l.error_50009,
    50013 => l.error_50013,
    50014 => l.error_50014,
    _ => error.status == 401 ? l.error_login : l.error_generic('${error.code}'),
  };
}

/// OAuth2 password grant errors (invalid_grant + description of CINEGATE-AUTHORIZATOR).
String loginErrorMessage(AppLocalizations l, ApiError error) {
  final description = (error.message ?? '').toLowerCase();
  if (description.contains('not verified')) return l.loginNotVerified;
  if (description.contains('locked')) return l.loginLocked;
  if (error.oauthError == 'invalid_grant' || error.status == 400 || error.status == 401) return l.loginInvalid;
  return l.error_generic('${error.status}');
}

String statusLabel(AppLocalizations l, String status) => switch (status) {
      'RESERVED' => l.status_RESERVED,
      'CONFIRMED' => l.status_CONFIRMED,
      'PAYMENT_PENDING' => l.status_PAYMENT_PENDING,
      'PAID' => l.status_PAID,
      'CANCELED' => l.status_CANCELED,
      'REFUNDED' => l.status_REFUNDED,
      _ => l.status_unknown(status),
    };

String cancelReasonLabel(AppLocalizations l, String? reason) => switch (reason) {
      'CUSTOMER' => l.cancel_CUSTOMER,
      'PAYMENT_REFUSED' => l.cancel_PAYMENT_REFUSED,
      'EXPIRED' => l.cancel_EXPIRED,
      'PARTNER_RELEASED' => l.cancel_PARTNER_RELEASED,
      'SHOWTIME_CANCELED' => l.cancel_SHOWTIME_CANCELED,
      'RESERVATION_LOST' => l.cancel_RESERVATION_LOST,
      _ => reason ?? '',
    };

String customerReasonLabel(AppLocalizations l, String reason) => switch (reason) {
      'CHANGE_OF_PLANS' => l.reason_CHANGE_OF_PLANS,
      'WRONG_SHOWTIME' => l.reason_WRONG_SHOWTIME,
      'WRONG_SEATS' => l.reason_WRONG_SEATS,
      'LATE_FOR_THE_SHOWTIME' => l.reason_LATE_FOR_THE_SHOWTIME,
      'OTHER' => l.reason_OTHER,
      _ => reason,
    };
