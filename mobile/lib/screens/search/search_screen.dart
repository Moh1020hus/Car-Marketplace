import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import '../../api/api_client.dart';
import '../../haptics.dart';
import '../../l10n/api_error_messages.dart';
import '../../l10n/formatters.dart';
import '../../models/listing.dart';
import '../../models/vehicle_options.dart';
import '../../search/recent_searches.dart';
import '../../theme.dart';
import '../../widgets/empty_state.dart';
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
  /// Injectable so tests can supply a store backed by mock preferences.
  final RecentSearchesStore? recentSearchesStore;

  const SearchScreen({super.key, this.recentSearchesStore});

  @override
  State<SearchScreen> createState() => _SearchScreenState();
}

class _SearchScreenState extends State<SearchScreen> {
  late final RecentSearchesStore _recentStore =
      widget.recentSearchesStore ?? RecentSearchesStore();
  List<SearchQuery> _recent = const [];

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
  void initState() {
    super.initState();
    _loadRecent();
  }

  Future<void> _loadRecent() async {
    final recent = await _recentStore.load();
    if (mounted) setState(() => _recent = recent);
  }

  Future<void> _saveRecent(SearchQuery query) async {
    await _recentStore.add(query);
    await _loadRecent();
  }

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

  String? _trimmedOrNull(TextEditingController c) {
    final text = c.text.trim();
    return text.isEmpty ? null : text;
  }

  SearchQuery _currentQuery() => SearchQuery(
        make: _trimmedOrNull(_makeController),
        model: _trimmedOrNull(_modelController),
        city: _trimmedOrNull(_cityController),
        minPrice: _minPrice,
        maxPrice: _maxPrice,
        minYear: _minYear,
        maxYear: _selectedMaxYear,
        minMileage: _minMileage,
        maxMileage: _manualMaxMileage,
        mileagePreset: _selectedMileagePreset,
        condition: _condition,
        fuelType: _fuelType,
        transmission: _transmission,
        bodyType: _bodyType,
      );

  void _applyQuery(SearchQuery q) {
    setState(() {
      _makeController.text = q.make ?? '';
      _modelController.text = q.model ?? '';
      _cityController.text = q.city ?? '';
      _minPriceController.text =
          q.minPrice == null ? '' : formatNumber(q.minPrice!);
      _maxPriceController.text =
          q.maxPrice == null ? '' : formatNumber(q.maxPrice!);
      _minYearController.text = q.minYear?.toString() ?? '';
      _maxYearController.text = q.maxYear?.toString() ?? '';
      _selectedMileagePreset = q.mileagePreset;
      _mileageController.text =
          (q.mileagePreset == null && q.maxMileage != null)
              ? q.maxMileage!.toString()
              : '';
      _condition = q.condition;
      _fuelType = q.fuelType;
      _transmission = q.transmission;
      _bodyType = q.bodyType;
    });
    _search();
  }

  /// Clears one filter, then re-runs the search if results are on screen.
  void _clearFilter(VoidCallback mutate) {
    setState(mutate);
    if (_results != null) _search();
  }

  String _priceLabel() {
    final min = _minPrice, max = _maxPrice;
    if (min != null && max != null) {
      return '${formatNumber(min)}–${formatNumber(max)}$_dollarSign';
    }
    if (min != null) return 'أكثر من ${formatNumber(min)}$_dollarSign';
    return 'أقل من ${formatNumber(max!)}$_dollarSign';
  }

  String _yearLabel() {
    final min = _minYear, max = _selectedMaxYear;
    if (min != null && max != null) return '$min–$max';
    if (min != null) return 'من $min';
    return 'حتى $max';
  }

  /// Descriptors for every active filter: a label and how to remove it.
  List<({String label, VoidCallback onRemove})> _activeFilters() {
    return [
      if (_trimmedOrNull(_makeController) != null)
        (
          label: _makeController.text.trim(),
          onRemove: () => _clearFilter(() => _makeController.clear())
        ),
      if (_trimmedOrNull(_modelController) != null)
        (
          label: _modelController.text.trim(),
          onRemove: () => _clearFilter(() => _modelController.clear())
        ),
      if (_trimmedOrNull(_cityController) != null)
        (
          label: _cityController.text.trim(),
          onRemove: () => _clearFilter(() => _cityController.clear())
        ),
      if (_minPrice != null || _maxPrice != null)
        (
          label: _priceLabel(),
          onRemove: () => _clearFilter(() {
            _minPriceController.clear();
            _maxPriceController.clear();
          })
        ),
      if (_minYear != null || _selectedMaxYear != null)
        (
          label: _yearLabel(),
          onRemove: () => _clearFilter(() {
            _minYearController.clear();
            _maxYearController.clear();
          })
        ),
      if (_selectedMileagePreset != null || _manualMaxMileage != null)
        (
          label: _selectedMileagePreset != null
              ? _mileagePresets[_selectedMileagePreset!].label
              : 'حتى ${formatNumber(_manualMaxMileage!)} كم',
          onRemove: () => _clearFilter(() {
            _selectedMileagePreset = null;
            _mileageController.clear();
          })
        ),
      if (_condition != null)
        (
          label: titleCase(_condition!),
          onRemove: () => _clearFilter(() => _condition = null)
        ),
      if (_fuelType != null)
        (
          label: titleCase(_fuelType!),
          onRemove: () => _clearFilter(() => _fuelType = null)
        ),
      if (_transmission != null)
        (
          label: titleCase(_transmission!),
          onRemove: () => _clearFilter(() => _transmission = null)
        ),
      if (_bodyType != null)
        (
          label: titleCase(_bodyType!),
          onRemove: () => _clearFilter(() => _bodyType = null)
        ),
    ];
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
      if (!loadMore) {
        // Persist for "recent searches" without blocking or risking the
        // search flow if storage is unavailable.
        unawaited(_saveRecent(_currentQuery()));
      }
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
                  color: AppSemantics.of(context).emphasisMedium,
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
          _ActiveFilterChips(
            filters: _activeFilters(),
            onClearAll: _clear,
          ),
          if (_results == null && !_loading)
            _RecentSearches(
              recent: _recent,
              onSelect: _applyQuery,
              onClear: () async {
                await _recentStore.clear();
                if (mounted) setState(() => _recent = const []);
              },
            ),
          const SizedBox(height: 14),
          LiquidGlass.panel(
            padding: EdgeInsets.zero,
            child: ExpansionTile(
              leading: Badge(
                label: Text('$_advancedFilterCount'),
                isLabelVisible: _advancedFilterCount > 0,
                child: Container(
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
                  '${toArabicDigits(formatNumber(_totalResults))} نتيجة',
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
              EmptyState(
                icon: Icons.search_off_rounded,
                title: 'لا توجد نتائج مطابقة',
                subtitle: 'جرّب توسيع خيارات البحث أو امسح الفلاتر وابدأ من جديد.',
                ctaLabel: 'مسح الفلاتر',
                ctaIcon: Icons.filter_alt_off_rounded,
                onCta: _clear,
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
                  AppHaptics.selection();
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
                    color: AppSemantics.of(context).emphasisMedium,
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
                onSelected: (isSelected) {
                  AppHaptics.selection();
                  onChanged(isSelected ? option : null);
                },
              ),
          ],
        ),
      ],
    );
  }
}

/// Short display label for a recent search: the free-text terms, else the
/// advanced selections, else a generic fallback.
String _recentLabel(SearchQuery q) {
  final terms = <String>[
    if (q.make != null && q.make!.isNotEmpty) q.make!,
    if (q.model != null && q.model!.isNotEmpty) q.model!,
    if (q.city != null && q.city!.isNotEmpty) q.city!,
  ];
  if (terms.isNotEmpty) return terms.join(' · ');
  final advanced = <String>[
    if (q.condition != null) titleCase(q.condition!),
    if (q.fuelType != null) titleCase(q.fuelType!),
    if (q.transmission != null) titleCase(q.transmission!),
    if (q.bodyType != null) titleCase(q.bodyType!),
  ];
  if (advanced.isNotEmpty) return advanced.join(' · ');
  return 'بحث متقدم';
}

/// Horizontal row of the currently-active filters, each individually
/// clearable, with a trailing "clear all".
class _ActiveFilterChips extends StatelessWidget {
  final List<({String label, VoidCallback onRemove})> filters;
  final VoidCallback onClearAll;

  const _ActiveFilterChips({required this.filters, required this.onClearAll});

  @override
  Widget build(BuildContext context) {
    if (filters.isEmpty) return const SizedBox.shrink();
    return Padding(
      padding: const EdgeInsets.only(top: 12),
      child: Wrap(
        spacing: 8,
        runSpacing: 8,
        textDirection: TextDirection.rtl,
        crossAxisAlignment: WrapCrossAlignment.center,
        children: [
          for (final filter in filters)
            InputChip(
              label: Text(filter.label),
              onDeleted: filter.onRemove,
              deleteIcon: const Icon(Icons.close_rounded, size: 16),
              visualDensity: VisualDensity.compact,
            ),
          ActionChip(
            label: const Text('مسح الكل'),
            avatar: const Icon(Icons.filter_alt_off_rounded, size: 16),
            onPressed: onClearAll,
          ),
        ],
      ),
    );
  }
}

/// Recent-search chips shown before any search is run; tapping re-runs one.
class _RecentSearches extends StatelessWidget {
  final List<SearchQuery> recent;
  final ValueChanged<SearchQuery> onSelect;
  final VoidCallback onClear;

  const _RecentSearches({
    required this.recent,
    required this.onSelect,
    required this.onClear,
  });

  @override
  Widget build(BuildContext context) {
    if (recent.isEmpty) return const SizedBox.shrink();
    return Padding(
      padding: const EdgeInsets.only(top: 16),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Row(
            children: [
              const Icon(Icons.history_rounded,
                  size: 18, color: AppColors.champagne),
              const SizedBox(width: 8),
              Text('عمليات بحث سابقة',
                  style: Theme.of(context).textTheme.titleSmall),
              const Spacer(),
              TextButton(onPressed: onClear, child: const Text('مسح')),
            ],
          ),
          const SizedBox(height: 4),
          Wrap(
            spacing: 8,
            runSpacing: 8,
            textDirection: TextDirection.rtl,
            children: [
              for (final query in recent)
                ActionChip(
                  label: Text(_recentLabel(query)),
                  avatar: const Icon(Icons.search_rounded, size: 16),
                  onPressed: () => onSelect(query),
                ),
            ],
          ),
        ],
      ),
    );
  }
}
