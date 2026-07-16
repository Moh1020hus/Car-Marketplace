class Dealer {
  final int id;
  final String name;
  final String email;
  final String? phone;
  final String? city;
  final String subscriptionTier;
  final DateTime createdAt;
  final bool emailVerified;

  Dealer({
    required this.id,
    required this.name,
    required this.email,
    required this.phone,
    required this.city,
    required this.subscriptionTier,
    required this.emailVerified,
    required this.createdAt,
  });

  factory Dealer.fromJson(Map<String, dynamic> json) {
    return Dealer(
      id: (json['id'] as num).toInt(),
      name: json['name'] as String,
      email: json['email'] as String,
      phone: json['phone'] as String?,
      city: json['city'] as String?,
      subscriptionTier: json['subscriptionTier'] as String,
      emailVerified: json['emailVerified'] as bool? ?? false,
      createdAt: DateTime.parse(json['createdAt'] as String),
    );
  }

  int get maxActiveListings => switch (subscriptionTier) {
        'FREE' => 5,
        'BASIC' => 30,
        _ => -1, // PREMIUM: unlimited
      };

  bool get needsProfileCompletion =>
      phone == null ||
      phone!.trim().isEmpty ||
      city == null ||
      city!.trim().isEmpty;
}
