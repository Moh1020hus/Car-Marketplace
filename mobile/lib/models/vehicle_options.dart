import '../l10n/arabic_labels.dart';

const conditionOptions = ['NEW', 'USED'];
const fuelTypeOptions = ['PETROL', 'DIESEL', 'HYBRID', 'ELECTRIC'];
const transmissionOptions = ['MANUAL', 'AUTOMATIC'];
const bodyTypeOptions = [
  'SEDAN',
  'SUV',
  'HATCHBACK',
  'COUPE',
  'PICKUP',
  'VAN',
  'OTHER'
];

String titleCase(String enumValue) => vehicleOptionLabel(enumValue);
