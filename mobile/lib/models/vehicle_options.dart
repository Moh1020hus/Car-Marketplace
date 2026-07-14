const conditionOptions = ['NEW', 'USED'];
const fuelTypeOptions = ['PETROL', 'DIESEL', 'HYBRID', 'ELECTRIC'];
const transmissionOptions = ['MANUAL', 'AUTOMATIC'];
const bodyTypeOptions = ['SEDAN', 'SUV', 'HATCHBACK', 'COUPE', 'PICKUP', 'VAN', 'OTHER'];

String titleCase(String enumValue) =>
    enumValue[0] + enumValue.substring(1).toLowerCase();
