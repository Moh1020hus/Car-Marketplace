class PublicDealer {
  final int id;
  final String name;
  final String? city;
  final String subscriptionTier;
  final DateTime createdAt;

  const PublicDealer({
    required this.id,
    required this.name,
    required this.city,
    required this.subscriptionTier,
    required this.createdAt,
  });

  factory PublicDealer.fromJson(Map<String, dynamic> json) {
    return PublicDealer(
      id: (json['id'] as num).toInt(),
      name: json['name'] as String,
      city: json['city'] as String?,
      subscriptionTier: json['subscriptionTier'] as String,
      createdAt: DateTime.parse(json['createdAt'] as String),
    );
  }
}
