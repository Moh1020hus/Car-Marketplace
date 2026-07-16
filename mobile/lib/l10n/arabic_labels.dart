const Map<String, String> _vehicleOptionLabels = {
  'NEW': 'جديدة',
  'USED': 'مستعملة',
  'PETROL': 'بنزين',
  'DIESEL': 'ديزل',
  'HYBRID': 'هجينة',
  'ELECTRIC': 'كهربائية',
  'MANUAL': 'يدوي',
  'AUTOMATIC': 'أوتوماتيكي',
  'SEDAN': 'سيدان',
  'SUV': 'رياضية متعددة الاستخدامات',
  'HATCHBACK': 'هاتشباك',
  'COUPE': 'كوبيه',
  'PICKUP': 'بيك أب',
  'VAN': 'فان',
  'OTHER': 'أخرى',
};

const Map<String, String> _listingStatusLabels = {
  'ACTIVE': 'نشط',
  'SOLD': 'مباع',
  'DRAFT': 'مسودة',
  'INACTIVE': 'غير نشط',
};

const Map<String, String> _subscriptionTierLabels = {
  'FREE': 'مجاني',
  'BASIC': 'أساسي',
  'PREMIUM': 'مميز',
};

String vehicleOptionLabel(String value) => _vehicleOptionLabels[value] ?? value;

String listingStatusLabel(String value) => _listingStatusLabels[value] ?? value;

String subscriptionTierLabel(String value) =>
    _subscriptionTierLabels[value] ?? value;
