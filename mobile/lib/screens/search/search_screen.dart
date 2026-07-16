import 'package:flutter/material.dart';

import '../../api/api_client.dart';
import '../../l10n/api_error_messages.dart';
import '../../models/listing.dart';
import '../../models/vehicle_options.dart';
import '../../theme.dart';
import '../../widgets/liquid_glass.dart';
import '../../widgets/listing_card.dart';

const String _dollarSign = r'$';

class SearchScreen extends StatefulWidget {
  const SearchScreen({super.key});

  @override
  State<SearchScreen> createState() => _SearchScreenState();
}

class _SearchScreenState extends State<SearchScreen> {
  static final int _maxYear = DateTime.now().year + 1;

  final _makeController = TextEditingController();
  final _modelController = TextEditingController();
  final _cityController = TextEditingController();
  RangeValues _priceRange = const RangeValues(0, 100000);
  RangeValues _yearRange = RangeValues(1990, _maxYear.toDouble());
  RangeValues _mileageRange = const RangeValues(0, 300000);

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

  @override
  void dispose() {
    _makeController.dispose();
    _modelController.dispose();
    _cityController.dispose();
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
          'minPrice': _priceRange.start > 0 ? _priceRange.start.round() : null,
          'maxPrice': _priceRange.end < 100000 ? _priceRange.end.round() : null,
          'minYear': _yearRange.start > 1990 ? _yearRange.start.round() : null,
          'maxYear': _yearRange.end < _maxYear ? _yearRange.end.round() : null,
          'minMileage':
              _mileageRange.start > 0 ? _mileageRange.start.round() : null,
          'maxMileage':
              _mileageRange.end < 300000 ? _mileageRange.end.round() : null,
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
      _priceRange = const RangeValues(0, 100000);
      _yearRange = RangeValues(1990, _maxYear.toDouble());
      _mileageRange = const RangeValues(0, 300000);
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
    if (_priceRange.start > 0 || _priceRange.end < 100000) count++;
    if (_yearRange.start > 1990 || _yearRange.end < _maxYear) count++;
    if (_mileageRange.start > 0 || _mileageRange.end < 300000) count++;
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
            padding: EdgeInsets.zero,
            child: ExpansionTile(
              leading: Container(
                padding: const EdgeInsets.all(8),
                decoration: BoxDecoration(
                  color: AppColors.blue.withOpacity(0.14),
                  borderRadius: BorderRadius.circular(12),
                ),
                child: const Icon(
                  Icons.tune_rounded,
                  color: AppColors.blue,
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
                _RangeFilter(
                  icon: Icons.payments_rounded,
                  title: 'السعر',
                  value:
                      '$_dollarSign${_priceRange.start.round()} - $_dollarSign${_priceRange.end.round()}',
                  slider: RangeSlider(
                    values: _priceRange,
                    min: 0,
                    max: 100000,
                    divisions: 50,
                    labels: RangeLabels(
                      '$_dollarSign${_priceRange.start.round()}',
                      '$_dollarSign${_priceRange.end.round()}',
                    ),
                    onChanged: (value) => setState(() => _priceRange = value),
                  ),
                ),
                const Divider(height: 24),
                _RangeFilter(
                  icon: Icons.calendar_month_rounded,
                  title: 'سنة الصنع',
                  value:
                      '${_yearRange.start.round()} - ${_yearRange.end.round()}',
                  slider: RangeSlider(
                    values: _yearRange,
                    min: 1990,
                    max: _maxYear.toDouble(),
                    divisions: _maxYear - 1990,
                    labels: RangeLabels(
                      _yearRange.start.round().toString(),
                      _yearRange.end.round().toString(),
                    ),
                    onChanged: (value) => setState(() => _yearRange = value),
                  ),
                ),
                const Divider(height: 24),
                _RangeFilter(
                  icon: Icons.speed_rounded,
                  title: 'المسافة المقطوعة',
                  value:
                      '${_mileageRange.start.round()} - ${_mileageRange.end.round()} كم',
                  slider: RangeSlider(
                    values: _mileageRange,
                    min: 0,
                    max: 300000,
                    divisions: 30,
                    labels: RangeLabels(
                      '${_mileageRange.start.round()} كم',
                      '${_mileageRange.end.round()} كم',
                    ),
                    onChanged: (value) => setState(() => _mileageRange = value),
                  ),
                ),
                const Divider(height: 28),
                _FilterChipRow(
                  label: 'الحالة',
                  options: conditionOptions,
                  selected: _condition,
                  onChanged: (value) => setState(() => _condition = value),
                ),
                const SizedBox(height: 16),
                _FilterChipRow(
                  label: 'نوع الوقود',
                  options: fuelTypeOptions,
                  selected: _fuelType,
                  onChanged: (value) => setState(() => _fuelType = value),
                ),
                const SizedBox(height: 16),
                _FilterChipRow(
                  label: 'ناقل الحركة',
                  options: transmissionOptions,
                  selected: _transmission,
                  onChanged: (value) => setState(() => _transmission = value),
                ),
                const SizedBox(height: 16),
                _FilterChipRow(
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
          if (_results != null && !_loading) ...[
            const SizedBox(height: 24),
            Row(
              children: [
                const Icon(Icons.grid_view_rounded, color: AppColors.blue),
                const SizedBox(width: 9),
                Text(
                  '$_totalResults نتيجة',
                  style: Theme.of(context).textTheme.titleMedium,
                ),
              ],
            ),
            const SizedBox(height: 12),
            for (final listing in _results!) ...[
              ListingCard(listing: listing),
              const SizedBox(height: 10),
            ],
            if (_hasMore && _results!.isNotEmpty)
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

class _RangeFilter extends StatelessWidget {
  final IconData icon;
  final String title;
  final String value;
  final Widget slider;

  const _RangeFilter({
    required this.icon,
    required this.title,
    required this.value,
    required this.slider,
  });

  @override
  Widget build(BuildContext context) {
    return Column(
      children: [
        Row(
          children: [
            Container(
              padding: const EdgeInsets.all(7),
              decoration: BoxDecoration(
                color: AppColors.blue.withOpacity(0.14),
                borderRadius: BorderRadius.circular(11),
              ),
              child: Icon(icon, color: AppColors.blue, size: 18),
            ),
            const SizedBox(width: 10),
            Text(title, style: Theme.of(context).textTheme.titleSmall),
            const Spacer(),
            Text(
              value,
              textDirection: TextDirection.ltr,
              style: Theme.of(context).textTheme.bodySmall?.copyWith(
                    color: Theme.of(context)
                        .colorScheme
                        .onSurface
                        .withOpacity(0.64),
                  ),
            ),
          ],
        ),
        slider,
      ],
    );
  }
}

class _FilterChipRow extends StatelessWidget {
  final String label;
  final List<String> options;
  final String? selected;
  final ValueChanged<String?> onChanged;

  const _FilterChipRow({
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
        Text(label, style: Theme.of(context).textTheme.titleSmall),
        const SizedBox(height: 9),
        Wrap(
          spacing: 8,
          runSpacing: 8,
          children: [
            for (final option in options)
              ChoiceChip(
                label: Text(titleCase(option)),
                selected: selected == option,
                checkmarkColor: AppColors.blue,
                onSelected: (isSelected) =>
                    onChanged(isSelected ? option : null),
              ),
          ],
        ),
      ],
    );
  }
}
