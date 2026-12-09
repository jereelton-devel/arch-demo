import 'json.dart';

class Account {
  const Account({
    required this.userId,
    required this.name,
    required this.email,
    this.phone,
    this.birthDate,
    this.document,
    required this.status,
    this.termsVersion,
    this.termsUpdateAvailable = false,
    this.emailVerifiedAt,
    this.pendingEmail,
  });

  final String userId;
  final String name;
  final String email;
  final String? phone;
  final DateTime? birthDate;

  /// Masked by the backend (***.982.247-**).
  final String? document;
  final String status;
  final String? termsVersion;
  final bool termsUpdateAvailable;
  final DateTime? emailVerifiedAt;

  /// Spec 017: new e-mail waiting for the confirmation (the login stays [email] until then).
  final String? pendingEmail;

  factory Account.fromJson(Map<String, dynamic> json) => Account(
        userId: json['userId'] as String? ?? '',
        name: json['name'] as String? ?? '',
        email: json['email'] as String? ?? '',
        phone: json['phone'] as String?,
        birthDate: json['birthDate'] == null ? null : DateTime.parse(json['birthDate'] as String),
        document: json['document'] as String?,
        status: json['status']?.toString() ?? '',
        termsVersion: json['termsVersion'] as String?,
        termsUpdateAvailable: json['termsUpdateAvailable'] as bool? ?? false,
        emailVerifiedAt: utc(json['emailVerifiedAt']),
        pendingEmail: json['pendingEmail'] as String?,
      );
}

class Terms {
  const Terms({required this.version, required this.content});

  final String version;
  final String content;

  factory Terms.fromJson(Map<String, dynamic> json) =>
      Terms(version: json['version'] as String, content: json['content'] as String? ?? '');
}

/// Data typed in the sign-up form (POST /accounts/sign-up).
class SignUpData {
  const SignUpData({
    required this.name,
    required this.email,
    required this.password,
    required this.document,
    this.phone,
    this.birthDate,
    required this.postalCode,
    required this.number,
    this.complement,
    required this.acceptedTermsVersion,
  });

  final String name;
  final String email;
  final String password;
  final String document;
  final String? phone;
  final DateTime? birthDate;
  final String postalCode;
  final String number;
  final String? complement;
  final String acceptedTermsVersion;

  Map<String, dynamic> toJson() => {
        'name': name,
        'email': email,
        'password': password,
        'document': document,
        if (phone != null && phone!.isNotEmpty) 'phone': phone,
        if (birthDate != null) 'birthDate': birthDate!.toIso8601String().substring(0, 10),
        'postalCode': postalCode,
        'number': number,
        if (complement != null && complement!.isNotEmpty) 'complement': complement,
        'acceptedTermsVersion': acceptedTermsVersion,
      };
}

/// Address of a postal code (CINEGATE-POSTAL-CODE, ViaCEP format), only to show it in the sign-up form.
class PostalAddress {
  const PostalAddress({required this.street, required this.district, required this.city, required this.state});

  final String street;
  final String district;
  final String city;
  final String state;

  factory PostalAddress.fromJson(Map<String, dynamic> json) => PostalAddress(
        street: json['logradouro'] as String? ?? '',
        district: json['bairro'] as String? ?? '',
        city: json['localidade'] as String? ?? '',
        state: json['uf'] as String? ?? '',
      );

  @override
  String toString() => [street, district, '$city/$state'].where((p) => p.isNotEmpty).join(' · ');
}
