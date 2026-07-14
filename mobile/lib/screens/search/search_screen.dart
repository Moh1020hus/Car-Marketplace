import 'package:flutter/material.dart';

import '../../api/api_client.dart';
import '../../models/listing.dart';
import '../../models/vehicle_options.dart';
import '../../widgets/listing_card.dart';

class SearchScreen extends StatefulWidget {
  const SearchScreen({super.key});

  @override
  State<SearchScreen> createState() => _SearchScreenState();
}

class _SearchScreenState extends State<SearchScreen> {
  final _makeController = TextEditingController();
  final _modelController = TextEditingController();
  final _cityController = TextEditingController();
  RangeValues _priceRange = const RangeValues(0, 100000);
  RangeValues _yearRange = const RangeValues(1990, 2026);
  RangeValues _mileageRange = const RangeValues(0, 300000);

  String? _condition;
  String? _fuelType;
  String? _transmission;
  String? _bodyType;

  List<Listing>? _results;
  bool _loading = false;
  String? _error;

  @override
  void dispose() {
    _makeController.dispose();
    _modelController.dispose();
    _cityController.dispose();
    super.dispose();
  }

  Future<void> _search() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final body = await ApiClient.instance.get('/api/listings', query: {
        'make': _makeController.text.trim().isEmpty ? null : _makeController.text.trim(),
        'model': _modelController.text.trim().isEmpty ? null : _modelController.text.trim(),
        'city': _cityController.text.trim().isEmpty ? null : _cityController.text.trim(),
        'minPrice': _priceRange.start > 0 ? _priceRange.start.round() : null,
        'maxPrice': _priceRange.end < 100000 ? _priceRange.end.round() : null,
        'minYear': _yearRange.start > 1990 ? _yearRange.start.round() : null,
        'maxYear': _yearRange.end < 2026 ? _yearRange.end.round() : null,
        'minMileage': _mileageRange.start > 0 ? _mileageRange.start.round() : null,
        'maxMileage': _mileageRange.end < 300000 ? _mileageRange.end.round() : null,
        'condition': _condition,
        'fuelType': _fuelType,
        'transmission': _transmission,
        'bodyType': _bodyType,
      });
      final content = (body as Map<String, dynamic>)['content'] as List<dynamic>;
      setState(() {
        _results = content.map((item) => Listing.fromJson(item as Map<String, dynamic>)).toList();
      });
    } catch (e) {
      setState(() => _error = '$e');
    } finally {
      setState(() => _loading = false);
    }
  }

  void _clear() {
    setState(() {
      _makeController.clear();
      _modelController.clear();
      _cityController.clear();
      _priceRange = const RangeValues(0, 100000);
      _yearRange = const RangeValues(1990, 2026);
      _mileageRange = const RangeValues(0, 300000);
      _condition = null;
      _fuelType = null;
      _transmission = null;
      _bodyType = null;
      _results = null;
    });
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: const Text('Search'),
        actions: [
          TextButton(onPressed: _clear, child: const Text('Clear')),
        ],
      ),
      body: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          Row(
            children: [
              Expanded(
                child: TextField(
                  controller: _makeController,
                  decoration: const InputDecoration(labelText: 'Make', hintText: 'Toyota'),
                ),
              ),
              const SizedBox(width: 12),
              Expanded(
                child: TextField(
                  controller: _modelController,
                  decoration: const InputDecoration(labelText: 'Model', hintText: 'Corolla'),
                ),
              ),
            ],
          ),
          const SizedBox(height: 12),
          TextField(
            controller: _cityController,
            decoration: const InputDecoration(labelText: 'City', hintText: 'Damascus'),
          ),
          const SizedBox(height: 20),
          Text(
            'Price: \$${_priceRange.start.round()} – \$${_priceRange.end.round()}',
            style: Theme.of(context).textTheme.bodyMedium,
          ),
          RangeSlider(
            values: _priceRange,
            min: 0,
            max: 100000,
            divisions: 50,
            labels: RangeLabels(
              '\$${_priceRange.start.round()}',
              '\$${_priceRange.end.round()}',
            ),
            onChanged: (v) => setState(() => _priceRange = v),
          ),
          const SizedBox(height: 8),
          Text(
            'Year: ${_yearRange.start.round()} – ${_yearRange.end.round()}',
            style: Theme.of(context).textTheme.bodyMedium,
          ),
          RangeSlider(
            values: _yearRange,
            min: 1990,
            max: 2026,
            divisions: 36,
            labels: RangeLabels(
              _yearRange.start.round().toString(),
              _yearRange.end.round().toString(),
            ),
            onChanged: (v) => setState(() => _yearRange = v),
          ),
          const SizedBox(height: 8),
          Text(
            'Mileage: ${_mileageRange.start.round()} – ${_mileageRange.end.round()} km',
            style: Theme.of(context).textTheme.bodyMedium,
          ),
          RangeSlider(
            values: _mileageRange,
            min: 0,
            max: 300000,
            divisions: 30,
            labels: RangeLabels(
              '${_mileageRange.start.round()} km',
              '${_mileageRange.end.round()} km',
            ),
            onChanged: (v) => setState(() => _mileageRange = v),
          ),
          const SizedBox(height: 16),
          _FilterChipRow(
            label: 'Condition',
            options: conditionOptions,
            selected: _condition,
            onChanged: (v) => setState(() => _condition = v),
          ),
          const SizedBox(height: 12),
          _FilterChipRow(
            label: 'Fuel type',
            options: fuelTypeOptions,
            selected: _fuelType,
            onChanged: (v) => setState(() => _fuelType = v),
          ),
          const SizedBox(height: 12),
          _FilterChipRow(
            label: 'Transmission',
            options: transmissionOptions,
            selected: _transmission,
            onChanged: (v) => setState(() => _transmission = v),
          ),
          const SizedBox(height: 12),
          _FilterChipRow(
            label: 'Body type',
            options: bodyTypeOptions,
            selected: _bodyType,
            onChanged: (v) => setState(() => _bodyType = v),
          ),
          const SizedBox(height: 20),
          FilledButton.icon(
            onPressed: _loading ? null : _search,
            icon: const Icon(Icons.search),
            label: const Text('Search'),
          ),
          const SizedBox(height: 20),
          if (_loading) const Center(child: CircularProgressIndicator()),
          if (_error != null)
            Padding(
              padding: const EdgeInsets.symmetric(vertical: 16),
              child: Text(_error!, style: TextStyle(color: Theme.of(context).colorScheme.error)),
            ),
          if (_results != null && !_loading) ...[
            Text(
              '${_results!.length} result${_results!.length == 1 ? '' : 's'}',
              style: Theme.of(context).textTheme.titleSmall,
            ),
            const SizedBox(height: 10),
            for (final listing in _results!) ...[
              ListingCard(listing: listing),
              const SizedBox(height: 10),
            ],
            if (_results!.isEmpty) const Center(child: Text('No matching listings.')),
          ],
        ],
      ),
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
        Text(label, style: Theme.of(context).textTheme.bodyMedium),
        const SizedBox(height: 6),
        Wrap(
          spacing: 8,
          runSpacing: 4,
          children: [
            for (final option in options)
              ChoiceChip(
                label: Text(titleCase(option)),
                selected: selected == option,
                onSelected: (isSelected) => onChanged(isSelected ? option : null),
              ),
          ],
        ),
      ],
    );
  }
}
