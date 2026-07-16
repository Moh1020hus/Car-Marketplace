import '../api/api_client.dart';

class Listing {
  final int id;
  final String make;
  final String model;
  final int year;
  final String priceUsd;
  final int? mileageKm;
  final String city;
  final bool boosted;
  final String status;
  final String? coverImageUrl;

  Listing({
    required this.id,
    required this.make,
    required this.model,
    required this.year,
    required this.priceUsd,
    required this.mileageKm,
    required this.city,
    required this.boosted,
    required this.status,
    required this.coverImageUrl,
  });

  factory Listing.fromJson(Map<String, dynamic> json) {
    return Listing(
      id: json['id'] as int,
      make: json['make'] as String,
      model: json['model'] as String,
      year: json['year'] as int,
      priceUsd: json['priceUsd'].toString(),
      mileageKm: (json['mileageKm'] as num?)?.toInt(),
      city: json['city'] as String,
      boosted: json['boosted'] as bool,
      status: json['status'] as String,
      coverImageUrl: json['coverImageUrl'] == null
          ? null
          : resolveMediaUrl(json['coverImageUrl'] as String),
    );
  }
}

class ListingDetail {
  final int id;
  final int dealerId;
  final String make;
  final String model;
  final int year;
  final String priceUsd;
  final int? mileageKm;
  final String city;
  final String? description;
  final String? condition;
  final String? fuelType;
  final String? transmission;
  final String? bodyType;
  final String status;
  final bool boosted;

  ListingDetail({
    required this.id,
    required this.dealerId,
    required this.make,
    required this.model,
    required this.year,
    required this.priceUsd,
    required this.mileageKm,
    required this.city,
    required this.description,
    required this.condition,
    required this.fuelType,
    required this.transmission,
    required this.bodyType,
    required this.status,
    required this.boosted,
  });

  factory ListingDetail.fromJson(Map<String, dynamic> json) {
    return ListingDetail(
      id: json['id'] as int,
      dealerId: json['dealerId'] as int,
      make: json['make'] as String,
      model: json['model'] as String,
      year: json['year'] as int,
      priceUsd: json['priceUsd'].toString(),
      mileageKm: json['mileageKm'] as int?,
      city: json['city'] as String,
      description: json['description'] as String?,
      condition: json['condition'] as String?,
      fuelType: json['fuelType'] as String?,
      transmission: json['transmission'] as String?,
      bodyType: json['bodyType'] as String?,
      status: json['status'] as String,
      boosted: json['boosted'] as bool,
    );
  }
}

class ListingImage {
  final int id;
  final String url;

  ListingImage({required this.id, required this.url});

  factory ListingImage.fromJson(Map<String, dynamic> json) {
    return ListingImage(
      id: json['id'] as int,
      url: resolveMediaUrl(json['url'] as String),
    );
  }
}
