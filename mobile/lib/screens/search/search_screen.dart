import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import '../../api/api_client.dart';
import '../../l10n/api_error_messages.dart';
import '../../models/listing.dart';
import '../../models/vehicle_options.dart';
import '../../theme.dart';
import '../../widgets/liquid_glass.dart';
import '../../widgets/listing_card.dart';
import '../../widgets/skeleton.dart';

const String _dollarSign = r'$';

const _mileagePresets = <({String label, int? min, int? max})>[
  (label: 'أقل من 50 ألف كم', min: null, max: 50000),
  (label: 'أقل من 100 ألف كم', min: null, max: 100000),
  (label: 'أقل من 150 ألف كم', min: null, max: 150000),
  (label: '150 ألف كم فأكثر', min: 150000, max: null),
];

class SearchScreen extends StatefulWidget {
  const SearchScreen({super.key});

  @override
  State<SearchScreen> createState() => _SearchScreenState();
}

class _SearchScreenState extends State<SearchScreen> {
  final _makeController = TextEditingController();
  final _modelController = TextEditingController();
  final _cityController = TextEditingController();
  final _minPriceController = TextEditingController();
  final _maxPriceController = TextEditingController();
  final _minYearController = TextEditingController();
  final _maxYearController = TextEditingController();
  final _mileageController = TextEditingController();
  int? _selectedMileagePreset;

  String? _condition;
  String? _fuelType;
  String? _transmission;
  String? _bodyType;

  List<Listing>? _results;
  bool _loading = false;
  bool _loadingMore = false;
  bool _hasMore = false;
  int _nextPage = 0;
  int _totalResults = 0;
  String? _error;
  String? _errorReference;

  int? _numericValue(TextEditingController controller) {
    final digits = controller.text.replaceAll(RegExp(r'[^0-9]'), '');
    final value = int.tryParse(digits);
    return value != null && value > 0 ? value : null;
  }

  int? get _minPrice => _numericValue(_minPriceController);
  int? get _maxPrice => _numericValue(_maxPriceController);
  int? get _minYear => _numericValue(_minYearController);
  int? get _selectedMaxYear => _numericValue(_maxYearController);

  int? get _manualMaxMileage {
    return _numericValue(_mileageController);
  }

  int? get _minMileage => _selectedMileagePreset == null
      ? null
      : _mileagePresets[_selectedMileagePreset!].min;

  int? get _maxMileage => _selectedMileagePreset == null
      ? _manualMaxMileage
      : _mileagePresets[_selectedMileagePreset!].max;

  @override
  void dispose() {
    _makeController.dispose();
    _modelController.dispose();
    _cityController.dispose();
    _minPriceController.dispose();
    _maxPriceController.dispose();
    _minYearController.dispose();
    _maxYearController.dispose();
    _mileageController.dispose();
    super.dispose();
  }

  Future<void> _search({bool loadMore = false}) async {
    setState(() {
      if (loadMore) {
        _loadingMore = true;
      } else {
        _loading = true;
      }
      _error = null;
      _errorReference = null;
    });
    try {
      final page = await ApiClient.instance.getPage<Listing>(
        '/api/listings',
        query: {
          'make': _makeController.text.trim().isEmpty
              ? null
              : _makeController.text.trim(),
          'model': _modelController.text.trim().isEmpty
              ? null
              : _modelController.text.trim(),
          'city': _cityController.text.trim().isEmpty
              ? null
              : _cityController.text.trim(),
          'minPrice': _minPrice,
          'maxPrice': _maxPrice,
          'minYear': _minYear,
          'maxYear': _selectedMaxYear,
          'minMileage': _minMileage,
          'maxMileage': _maxMileage,
          'condition': _condition,
          'fuelType': _fuelType,
          'transmission': _transmission,
          'bodyType': _bodyType,
          'page': loadMore ? _nextPage : 0,
          'size': 20,
        },
        decodeItem: (item) => Listing.fromJson(item as Map<String, dynamic>),
      );
      if (!mounted) return;
      setState(() {
        _results = loadMore ? [...?_results, ...page.content] : page.content;
        _hasMore = page.hasNext;
        _nextPage = page.number + 1;
        _totalResults = page.totalElements;
      });
    } catch (error) {
      if (mounted) {
        setState(() {
          _error = localizedApiError(error);
          _errorReference = apiErrorReference(error);
        });
      }
    } finally {
      if (mounted) {
        setState(() {
          _loading = false;
          _loadingMore = false;
        });
      }
    }
  }

  void _clear() {
    setState(() {
      _makeController.clear();
      _modelController.clear();
      _cityController.clear();
      _minPriceController.clear();
      _maxPriceController.clear();
      _minYearController.clear();
      _maxYearController.clear();
      _mileageController.clear();
      _selectedMileagePreset = null;
      _condition = null;
      _fuelType = null;
      _transmission = null;
      _bodyType = null;
      _results = null;
      _hasMore = false;
      _nextPage = 0;
      _totalResults = 0;
      _error = null;
      _errorReference = null;
    });
  }

  int get _advancedFilterCount {
    var count = 0;
    if (_minPrice != null || _maxPrice != null) count++;
    if (_minYear != null || _selectedMaxYear != null) count++;
    if (_selectedMileagePreset != null || _manualMaxMileage != null) count++;
    if (_condition != null) count++;
    if (_fuelType != null) count++;
    if (_transmission != null) count++;
    if (_bodyType != null) count++;
    return count;
  }

  @override
  Widget build(BuildContext context) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    return Scaffold(
      backgroundColor: Colors.transparent,
      appBar: AppBar(
        title: const Text('البحث'),
        actions: [
          IconButton(
            onPressed: _clear,
            tooltip: 'إعادة تعيين',
            icon: const Icon(Icons.refresh_rounded),
          ),
          const SizedBox(width: 8),
        ],
      ),
      body: ListView(
        padding: const EdgeInsets.fromLTRB(16, 4, 16, 116),
        children: [
          Text(
            'اعثر على سيارتك القادمة',
            style: Theme.of(context).textTheme.headlineSmall,
          ),
          const SizedBox(height: 6),
          Text(
            'حدّد التفاصيل المناسبة واكتشف أفضل الإعلانات لك.',
            style: Theme.of(context).textTheme.bodyMedium?.copyWith(
                  color:
                      Theme.of(context).colorScheme.onSurface.withOpacity(0.62),
                ),
          ),
          const SizedBox(height: 18),
          LayoutBuilder(
            builder: (context, constraints) {
              final wide = constraints.maxWidth >= 480;
              final make = TextField(
                controller: _makeController,
                decoration: const InputDecoration(
                  labelText: 'الماركة',
                  hintText: 'تويوتا',
                  prefixIcon: Icon(Icons.directions_car_rounded),
                ),
              );
              final model = TextField(
                controller: _modelController,
                decoration: const InputDecoration(
                  labelText: 'الطراز',
                  hintText: 'كورولا',
                  prefixIcon: Icon(Icons.badge_outlined),
                ),
              );
              return LiquidGlass(
                child: Column(
                  children: [
                    if (wide)
                      Row(
                        children: [
                          Expanded(child: make),
                          const SizedBox(width: 12),
                          Expanded(child: model),
                        ],
                      )
                    else ...[
                      make,
                      const SizedBox(height: 12),
                      model,
                    ],
                    const SizedBox(height: 12),
                    TextField(
                      controller: _cityController,
                      decoration: const InputDecoration(
                        labelText: 'المدينة',
                        hintText: 'دمشق',
                        prefixIcon: Icon(Icons.location_on_rounded),
                      ),
                    ),
                  ],
                ),
              );
            },
          ),
          const SizedBox(height: 14),
          FilledButton.icon(
            onPressed: _loading ? null : _search,
            icon: _loading
                ? const SizedBox(
                    width: 18,
                    height: 18,
                    child: CircularProgressIndicator(strokeWidth: 2),
                  )
                : const Icon(Icons.search_rounded),
            label: Text(_loading ? 'جارٍ البحث...' : 'البحث عن سيارات'),
          ),
          const SizedBox(height: 14),
          LiquidGlass(
            tint: isDark ? Colors.white : AppColors.linen,
            opacity: isDark ? 0.03 : 0.72,
            blur: 16,
            borderColor: isDark
                ? Colors.white.withOpacity(0.08)
                : AppColors.charcoal.withOpacity(0.08),
            borderWidth: 1,
            padding: EdgeInsets.zero,
            child: ExpansionTile(
              leading: Container(
                padding: const EdgeInsets.all(8),
                decoration: BoxDecoration(
                  color: Colors.transparent,
                  borderRadius: BorderRadius.circular(8),
                  border: Border.all(
                    color: AppColors.hairline,
                    width: 0.7,
                  ),
                ),
                child: const Icon(
                  Icons.tune_rounded,
                  color: AppColors.champagne,
                  size: 19,
                ),
              ),
              title: const Text(
                'فلاتر متقدمة',
                style: TextStyle(fontWeight: FontWeight.w700),
              ),
              subtitle: Text(
                _advancedFilterCount == 0
                    ? 'السعر والسنة والمواصفات'
                    : '$_advancedFilterCount فلاتر نشطة',
              ),
              tilePadding: const EdgeInsets.symmetric(horizontal: 16),
              childrenPadding: const EdgeInsets.fromLTRB(16, 0, 16, 16),
              shape: const Border(),
              collapsedShape: const Border(),
              children: [
                const Divider(height: 1),
                const SizedBox(height: 14),
                _NumericRangeFilter(
                  icon: Icons.payments_rounded,
                  title: 'السعر',
                  minController: _minPriceController,
                  maxController: _maxPriceController,
                  minKey: const Key('minPriceInput'),
                  maxKey: const Key('maxPriceInput'),
                  hintText: '12,500',
                  suffixText: _dollarSign,
                  inputFormatters: const [_ThousandsSeparatorFormatter()],
                  onChanged: (_) => setState(() {}),
                ),
                const _FilterDivider(),
                _NumericRangeFilter(
                  icon: Icons.calendar_month_rounded,
                  title: 'سنة الصنع',
                  minController: _minYearController,
                  maxController: _maxYearController,
                  minKey: const Key('minYearInput'),
                  maxKey: const Key('maxYearInput'),
                  hintText: '2015',
                  maxLength: 4,
                  inputFormatters: [FilteringTextInputFormatter.digitsOnly],
                  onChanged: (_) => setState(() {}),
                ),
                const _FilterDivider(),
                _MileageFilter(
                  controller: _mileageController,
                  selectedPreset: _selectedMileagePreset,
                  onPresetChanged: (index) {
                    setState(() {
                      _selectedMileagePreset = index;
                      if (index != null) _mileageController.clear();
                    });
                  },
                  onManualChanged: (_) {
                    setState(() => _selectedMileagePreset = null);
                  },
                ),
                const _FilterDivider(),
                _FilterChipRow(
                  icon: Icons.verified_outlined,
                  label: 'الحالة',
                  options: conditionOptions,
                  selected: _condition,
                  onChanged: (value) => setState(() => _condition = value),
                ),
                const SizedBox(height: 16),
                _FilterChipRow(
                  icon: Icons.local_gas_station_outlined,
                  label: 'نوع الوقود',
                  options: fuelTypeOptions,
                  selected: _fuelType,
                  onChanged: (value) => setState(() => _fuelType = value),
                ),
                const SizedBox(height: 16),
                _FilterChipRow(
                  icon: Icons.settings_outlined,
                  label: 'ناقل الحركة',
                  options: transmissionOptions,
                  selected: _transmission,
                  onChanged: (value) => setState(() => _transmission = value),
                ),
                const SizedBox(height: 16),
                _FilterChipRow(
                  icon: Icons.directions_car_outlined,
                  label: 'نوع الهيكل',
                  options: bodyTypeOptions,
                  selected: _bodyType,
                  onChanged: (value) => setState(() => _bodyType = value),
                ),
              ],
            ),
          ),
          if (_error != null) ...[
            const SizedBox(height: 14),
            LiquidGlass(
              tint: Theme.of(context).colorScheme.error,
              opacity: 0.12,
              child: Text(
                [
                  _error!,
                  if (_errorReference != null) _errorReference!,
                ].join('\n'),
                style: TextStyle(color: Theme.of(context).colorScheme.error),
              ),
            ),
          ],
          if (_loading) ...[
            const SizedBox(height: 24),
            // Results skeleton under the (still usable) filter area.
            Shimmer(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  const SkeletonLine(height: 16, widthFactor: 0.3),
                  const SizedBox(height: 12),
                  for (var i = 0; i < 6; i++) ...const [
                    SkeletonListTile(lines: 3),
                    SizedBox(height: 10),
                  ],
                ],
              ),
            ),
          ],
          if (_results != null && !_loading) ...[
            const SizedBox(height: 24),
            Row(
              children: [
                const Icon(Icons.grid_view_rounded, color: AppColors.champagne),
                const SizedBox(width: 9),
                Text(
                  '$_totalResults نتيجة',
                  style: Theme.of(context).textTheme.titleMedium,
                ),
              ],
            ),
            const SizedBox(height: 12),
            for (final listing in _results!) ...[
              ListingCard(listing: listing, heroTag: 'search-${listing.id}'),
              const SizedBox(height: 10),
            ],
            if (_hasMore && _results!.isNotEmpty) ...[
              OutlinedButton.icon(
                onPressed: _loadingMore ? null : () => _search(loadMore: true),
                icon: _loadingMore
                    ? const SizedBox(
                        width: 16,
                        height: 16,
                        child: CircularProgressIndicator(strokeWidth: 2),
                      )
                    : const Icon(Icons.expand_more_rounded),
                label: const Text('عرض المزيد'),
              ),
              // The next page "materializes" below the pagination button.
              if (_loadingMore) ...const [
                SizedBox(height: 10),
                Shimmer(
                  child: Column(
                    children: [
                      SkeletonListTile(lines: 3),
                      SizedBox(height: 10),
                      SkeletonListTile(lines: 3),
                    ],
                  ),
                ),
              ],
            ],
            if (_results!.isEmpty)
              const LiquidGlass(
                child: Padding(
                  padding: EdgeInsets.symmetric(vertical: 18),
                  child: Center(
                    child: Text(
                      'لا توجد إعلانات مطابقة. جرّب توسيع خيارات البحث.',
                    ),
                  ),
                ),
              ),
          ],
        ],
      ),
    );
  }
}

class _NumericRangeFilter extends StatelessWidget {
  final IconData icon;
  final String title;
  final TextEditingController minController;
  final TextEditingController maxController;
  final Key minKey;
  final Key maxKey;
  final String hintText;
  final String? suffixText;
  final int? maxLength;
  final List<TextInputFormatter> inputFormatters;
  final ValueChanged<String> onChanged;

  const _NumericRangeFilter({
    required this.icon,
    required this.title,
    required this.minController,
    required this.maxController,
    required this.minKey,
    required this.maxKey,
    required this.hintText,
    required this.inputFormatters,
    required this.onChanged,
    this.suffixText,
    this.maxLength,
  });

  Widget _input({
    required BuildContext context,
    required Key key,
    required TextEditingController controller,
    required String label,
    required TextInputAction textInputAction,
  }) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final outlineColor = isDark
        ? Colors.white.withOpacity(0.10)
        : AppColors.charcoal.withOpacity(0.13);
    final border = OutlineInputBorder(
      borderRadius: BorderRadius.circular(AppRadii.control),
      borderSide: BorderSide(color: outlineColor, width: 0.8),
    );

    return TextField(
      key: key,
      controller: controller,
      keyboardType: const TextInputType.numberWithOptions(
        decimal: false,
        signed: false,
      ),
      textInputAction: textInputAction,
      textDirection: TextDirection.ltr,
      textAlign: TextAlign.right,
      inputFormatters: inputFormatters,
      maxLength: maxLength,
      onChanged: onChanged,
      decoration: InputDecoration(
        labelText: label,
        hintText: hintText,
        floatingLabelBehavior: FloatingLabelBehavior.always,
        suffixText: suffixText,
        counterText: '',
        filled: true,
        fillColor: isDark
            ? Colors.white.withOpacity(0.035)
            : AppColors.linen.withOpacity(0.86),
        enabledBorder: border,
        focusedBorder: border.copyWith(
          borderSide: const BorderSide(
            color: AppColors.champagne,
            width: 1,
          ),
        ),
        contentPadding: const EdgeInsets.symmetric(
          horizontal: 14,
          vertical: 15,
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        _FilterSectionHeader(
          icon: icon,
          title: title,
        ),
        const SizedBox(height: 12),
        Directionality(
          textDirection: TextDirection.rtl,
          child: Row(
            children: [
              Expanded(
                child: _input(
                  context: context,
                  key: minKey,
                  controller: minController,
                  label: 'من',
                  textInputAction: TextInputAction.next,
                ),
              ),
              const SizedBox(width: 12),
              Expanded(
                child: _input(
                  context: context,
                  key: maxKey,
                  controller: maxController,
                  label: 'إلى',
                  textInputAction: TextInputAction.done,
                ),
              ),
            ],
          ),
        ),
      ],
    );
  }
}

class _FilterDivider extends StatelessWidget {
  const _FilterDivider();

  @override
  Widget build(BuildContext context) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    return Divider(
      height: 30,
      thickness: 1,
      color: AppColors.champagne.withOpacity(isDark ? 0.16 : 0.24),
    );
  }
}

class _ThousandsSeparatorFormatter extends TextInputFormatter {
  const _ThousandsSeparatorFormatter();

  String _format(String digits) {
    final buffer = StringBuffer();
    for (var index = 0; index < digits.length; index++) {
      if (index > 0 && (digits.length - index) % 3 == 0) {
        buffer.write(',');
      }
      buffer.write(digits[index]);
    }
    return buffer.toString();
  }

  @override
  TextEditingValue formatEditUpdate(
    TextEditingValue oldValue,
    TextEditingValue newValue,
  ) {
    final digits = newValue.text.replaceAll(RegExp(r'[^0-9]'), '');
    if (digits.isEmpty) return TextEditingValue.empty;

    final selectionOffset = newValue.selection.baseOffset < 0
        ? newValue.text.length
        : newValue.selection.baseOffset.clamp(0, newValue.text.length).toInt();
    final digitsBeforeCursor = newValue.text
        .substring(0, selectionOffset)
        .replaceAll(RegExp(r'[^0-9]'), '')
        .length;
    final formatted = _format(digits);

    var formattedCursor = 0;
    var digitsSeen = 0;
    while (
        formattedCursor < formatted.length && digitsSeen < digitsBeforeCursor) {
      if (RegExp(r'[0-9]').hasMatch(formatted[formattedCursor])) {
        digitsSeen++;
      }
      formattedCursor++;
    }

    return TextEditingValue(
      text: formatted,
      selection: TextSelection.collapsed(offset: formattedCursor),
    );
  }
}

class _FilterSectionHeader extends StatelessWidget {
  final IconData icon;
  final String title;

  const _FilterSectionHeader({
    required this.icon,
    required this.title,
  });

  @override
  Widget build(BuildContext context) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    return Row(
      textDirection: TextDirection.rtl,
      mainAxisAlignment: MainAxisAlignment.start,
      children: [
        Container(
          width: 34,
          height: 34,
          decoration: BoxDecoration(
            color: isDark
                ? Colors.white.withOpacity(0.025)
                : AppColors.linen.withOpacity(0.72),
            borderRadius: BorderRadius.circular(8),
            border: Border.all(
              color: isDark
                  ? Colors.white.withOpacity(0.08)
                  : AppColors.charcoal.withOpacity(0.08),
              width: 0.8,
            ),
          ),
          child: Icon(icon, color: AppColors.champagne, size: 18),
        ),
        const SizedBox(width: 10),
        Text(title, style: Theme.of(context).textTheme.titleSmall),
      ],
    );
  }
}

class _MileageFilter extends StatelessWidget {
  final TextEditingController controller;
  final int? selectedPreset;
  final ValueChanged<int?> onPresetChanged;
  final ValueChanged<String> onManualChanged;

  const _MileageFilter({
    required this.controller,
    required this.selectedPreset,
    required this.onPresetChanged,
    required this.onManualChanged,
  });

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final outlineColor = isDark
        ? Colors.white.withOpacity(0.10)
        : AppColors.charcoal.withOpacity(0.13);
    final inputBorder = OutlineInputBorder(
      borderRadius: BorderRadius.circular(AppRadii.control),
      borderSide: BorderSide(color: outlineColor, width: 0.8),
    );

    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        const _FilterSectionHeader(
          icon: Icons.speed_rounded,
          title: 'المسافة المقطوعة',
        ),
        const SizedBox(height: 12),
        GridView.builder(
          key: const Key('mileagePresetGrid'),
          shrinkWrap: true,
          primary: false,
          physics: const NeverScrollableScrollPhysics(),
          gridDelegate: const SliverGridDelegateWithFixedCrossAxisCount(
            crossAxisCount: 2,
            crossAxisSpacing: 8,
            mainAxisSpacing: 8,
            childAspectRatio: 3,
          ),
          itemCount: _mileagePresets.length,
          itemBuilder: (context, index) {
            final selected = selectedPreset == index;
            return SizedBox.expand(
              child: ChoiceChip(
                key: Key('mileagePreset-$index'),
                label: Center(
                  child: Text(
                    _mileagePresets[index].label,
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                    textAlign: TextAlign.center,
                  ),
                ),
                selected: selected,
                showCheckmark: false,
                labelStyle: TextStyle(
                  color: selected
                      ? theme.scaffoldBackgroundColor
                      : theme.colorScheme.onSurface,
                  fontSize: 12,
                  fontWeight: selected ? FontWeight.w600 : FontWeight.w400,
                ),
                onSelected: (isSelected) {
                  onPresetChanged(isSelected ? index : null);
                },
              ),
            );
          },
        ),
        const SizedBox(height: 12),
        SizedBox(
          width: double.infinity,
          child: TextField(
            key: const Key('manualMileageInput'),
            controller: controller,
            keyboardType: const TextInputType.numberWithOptions(
              decimal: false,
              signed: false,
            ),
            textDirection: TextDirection.ltr,
            textAlign: TextAlign.right,
            inputFormatters: [FilteringTextInputFormatter.digitsOnly],
            maxLength: 8,
            onChanged: onManualChanged,
            decoration: InputDecoration(
              labelText: 'حد أقصى مخصص',
              floatingLabelBehavior: FloatingLabelBehavior.always,
              suffixIcon: Center(
                widthFactor: 1,
                heightFactor: 1,
                child: Text(
                  'كم',
                  style: theme.textTheme.bodyMedium?.copyWith(
                    color: theme.colorScheme.onSurface.withOpacity(0.62),
                  ),
                ),
              ),
              suffixIconConstraints:
                  const BoxConstraints(minWidth: 44, minHeight: 0),
              counterText: '',
              filled: true,
              fillColor: isDark
                  ? Colors.white.withOpacity(0.035)
                  : AppColors.linen.withOpacity(0.86),
              enabledBorder: inputBorder,
              focusedBorder: inputBorder.copyWith(
                borderSide: const BorderSide(
                  color: AppColors.champagne,
                  width: 1,
                ),
              ),
            ),
          ),
        ),
      ],
    );
  }
}

class _FilterChipRow extends StatelessWidget {
  final String label;
  final IconData icon;
  final List<String> options;
  final String? selected;
  final ValueChanged<String?> onChanged;

  const _FilterChipRow({
    required this.icon,
    required this.label,
    required this.options,
    required this.selected,
    required this.onChanged,
  });

  @override
  Widget build(BuildContext context) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        _FilterSectionHeader(icon: icon, title: label),
        const SizedBox(height: 12),
        Wrap(
          textDirection: TextDirection.rtl,
          alignment: WrapAlignment.start,
          runAlignment: WrapAlignment.start,
          spacing: 8,
          runSpacing: 8,
          children: [
            for (final option in options)
              ChoiceChip(
                label: Text(titleCase(option)),
                selected: selected == option,
                showCheckmark: false,
                labelStyle: TextStyle(
                  color: selected == option
                      ? Theme.of(context).scaffoldBackgroundColor
                      : Theme.of(context).colorScheme.onSurface,
                  fontWeight:
                      selected == option ? FontWeight.w600 : FontWeight.w400,
                ),
                onSelected: (isSelected) =>
                    onChanged(isSelected ? option : null),
              ),
          ],
        ),
      ],
    );
  }
}
