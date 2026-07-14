import 'package:flutter/material.dart';
import 'package:image_picker/image_picker.dart';

import '../../api/api_client.dart';
import '../../models/listing.dart';
import '../../models/vehicle_options.dart';

class AddEditListingScreen extends StatefulWidget {
  final int? listingId;

  const AddEditListingScreen({super.key, this.listingId});

  @override
  State<AddEditListingScreen> createState() => _AddEditListingScreenState();
}

class _AddEditListingScreenState extends State<AddEditListingScreen> {
  final _formKey = GlobalKey<FormState>();
  final _makeController = TextEditingController();
  final _modelController = TextEditingController();
  final _yearController = TextEditingController();
  final _priceController = TextEditingController();
  final _mileageController = TextEditingController();
  final _cityController = TextEditingController();
  final _descriptionController = TextEditingController();

  String? _condition;
  String? _fuelType;
  String? _transmission;
  String? _bodyType;

  int _step = 0;
  int? _listingId;
  bool _busy = false;
  String? _error;
  List<ListingImage> _images = [];

  bool get _isEditing => widget.listingId != null;

  @override
  void initState() {
    super.initState();
    _listingId = widget.listingId;
    if (_isEditing) _loadExisting();
  }

  @override
  void dispose() {
    _makeController.dispose();
    _modelController.dispose();
    _yearController.dispose();
    _priceController.dispose();
    _mileageController.dispose();
    _cityController.dispose();
    _descriptionController.dispose();
    super.dispose();
  }

  Future<void> _loadExisting() async {
    setState(() => _busy = true);
    try {
      final json = await ApiClient.instance.get('/api/listings/$_listingId');
      final detail = ListingDetail.fromJson(json as Map<String, dynamic>);
      _makeController.text = detail.make;
      _modelController.text = detail.model;
      _yearController.text = detail.year.toString();
      _priceController.text = detail.priceUsd;
      _mileageController.text = (detail.mileageKm ?? 0).toString();
      _cityController.text = detail.city;
      _descriptionController.text = detail.description ?? '';
      _condition = detail.condition;
      _fuelType = detail.fuelType;
      _transmission = detail.transmission;
      _bodyType = detail.bodyType;
      await _loadImages();
    } catch (e) {
      setState(() => _error = '$e');
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _loadImages() async {
    final json = await ApiClient.instance.get('/api/listings/$_listingId/images');
    setState(() {
      _images = (json as List<dynamic>)
          .map((item) => ListingImage.fromJson(item as Map<String, dynamic>))
          .toList();
    });
  }

  Future<void> _saveDetails() async {
    if (!_formKey.currentState!.validate()) return;
    setState(() {
      _busy = true;
      _error = null;
    });
    final body = {
      'make': _makeController.text.trim(),
      'model': _modelController.text.trim(),
      'year': int.parse(_yearController.text.trim()),
      'priceUsd': double.parse(_priceController.text.trim()),
      'mileageKm': int.parse(_mileageController.text.trim()),
      'city': _cityController.text.trim(),
      'description': _descriptionController.text.trim(),
      'condition': _condition,
      'fuelType': _fuelType,
      'transmission': _transmission,
      'bodyType': _bodyType,
    };
    try {
      if (_isEditing) {
        await ApiClient.instance.put('/api/listings/$_listingId', body: body);
        await _loadImages();
      } else {
        final json = await ApiClient.instance.post('/api/listings', body: body);
        _listingId = (json as Map<String, dynamic>)['id'] as int;
      }
      setState(() => _step = 1);
    } catch (e) {
      setState(() => _error = '$e');
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _pickAndUpload() async {
    final picked = await ImagePicker().pickImage(source: ImageSource.gallery, imageQuality: 85);
    if (picked == null) return;
    setState(() => _busy = true);
    try {
      await ApiClient.instance.uploadFile(
        '/api/listings/$_listingId/images',
        fieldName: 'file',
        filePath: picked.path,
      );
      await _loadImages();
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text('$e')));
      }
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _deleteImage(int imageId) async {
    setState(() => _busy = true);
    try {
      await ApiClient.instance.delete('/api/listings/$_listingId/images/$imageId');
      await _loadImages();
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text('$e')));
      }
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: Text(_isEditing ? 'Edit listing' : 'Sell your car')),
      body: Stepper(
        currentStep: _step,
        controlsBuilder: (context, details) => Padding(
          padding: const EdgeInsets.only(top: 16),
          child: Row(
            children: [
              if (_step == 0)
                FilledButton(
                  onPressed: _busy ? null : _saveDetails,
                  child: _busy
                      ? const SizedBox(
                          width: 18, height: 18, child: CircularProgressIndicator(strokeWidth: 2))
                      : const Text('Continue'),
                )
              else
                FilledButton(
                  onPressed: () => Navigator.of(context).pop(true),
                  child: const Text('Done'),
                ),
            ],
          ),
        ),
        onStepTapped: (i) {
          if (i == 0 || _listingId != null) setState(() => _step = i);
        },
        steps: [
          Step(
            title: const Text('Details'),
            isActive: _step == 0,
            state: _step > 0 ? StepState.complete : StepState.indexed,
            content: Form(
              key: _formKey,
              child: Column(
                children: [
                  Row(
                    children: [
                      Expanded(
                        child: TextFormField(
                          controller: _makeController,
                          decoration: const InputDecoration(labelText: 'Make'),
                          validator: (v) => (v == null || v.isEmpty) ? 'Required' : null,
                        ),
                      ),
                      const SizedBox(width: 12),
                      Expanded(
                        child: TextFormField(
                          controller: _modelController,
                          decoration: const InputDecoration(labelText: 'Model'),
                          validator: (v) => (v == null || v.isEmpty) ? 'Required' : null,
                        ),
                      ),
                    ],
                  ),
                  const SizedBox(height: 12),
                  Row(
                    children: [
                      Expanded(
                        child: TextFormField(
                          controller: _yearController,
                          keyboardType: TextInputType.number,
                          decoration: const InputDecoration(labelText: 'Year'),
                          validator: (v) =>
                              (v == null || int.tryParse(v) == null) ? 'Invalid' : null,
                        ),
                      ),
                      const SizedBox(width: 12),
                      Expanded(
                        child: TextFormField(
                          controller: _mileageController,
                          keyboardType: TextInputType.number,
                          decoration: const InputDecoration(labelText: 'Mileage (km)'),
                          validator: (v) =>
                              (v == null || int.tryParse(v) == null) ? 'Invalid' : null,
                        ),
                      ),
                    ],
                  ),
                  const SizedBox(height: 12),
                  TextFormField(
                    controller: _priceController,
                    keyboardType: const TextInputType.numberWithOptions(decimal: true),
                    decoration: const InputDecoration(labelText: 'Price (USD)'),
                    validator: (v) =>
                        (v == null || double.tryParse(v) == null) ? 'Invalid' : null,
                  ),
                  const SizedBox(height: 12),
                  TextFormField(
                    controller: _cityController,
                    decoration: const InputDecoration(labelText: 'City'),
                    validator: (v) => (v == null || v.isEmpty) ? 'Required' : null,
                  ),
                  const SizedBox(height: 12),
                  Row(
                    children: [
                      Expanded(
                        child: DropdownButtonFormField<String>(
                          value: _condition,
                          decoration: const InputDecoration(labelText: 'Condition'),
                          items: conditionOptions
                              .map((v) => DropdownMenuItem(value: v, child: Text(titleCase(v))))
                              .toList(),
                          onChanged: (v) => setState(() => _condition = v),
                        ),
                      ),
                      const SizedBox(width: 12),
                      Expanded(
                        child: DropdownButtonFormField<String>(
                          value: _fuelType,
                          decoration: const InputDecoration(labelText: 'Fuel type'),
                          items: fuelTypeOptions
                              .map((v) => DropdownMenuItem(value: v, child: Text(titleCase(v))))
                              .toList(),
                          onChanged: (v) => setState(() => _fuelType = v),
                        ),
                      ),
                    ],
                  ),
                  const SizedBox(height: 12),
                  Row(
                    children: [
                      Expanded(
                        child: DropdownButtonFormField<String>(
                          value: _transmission,
                          decoration: const InputDecoration(labelText: 'Transmission'),
                          items: transmissionOptions
                              .map((v) => DropdownMenuItem(value: v, child: Text(titleCase(v))))
                              .toList(),
                          onChanged: (v) => setState(() => _transmission = v),
                        ),
                      ),
                      const SizedBox(width: 12),
                      Expanded(
                        child: DropdownButtonFormField<String>(
                          value: _bodyType,
                          decoration: const InputDecoration(labelText: 'Body type'),
                          items: bodyTypeOptions
                              .map((v) => DropdownMenuItem(value: v, child: Text(titleCase(v))))
                              .toList(),
                          onChanged: (v) => setState(() => _bodyType = v),
                        ),
                      ),
                    ],
                  ),
                  const SizedBox(height: 12),
                  TextFormField(
                    controller: _descriptionController,
                    maxLines: 4,
                    decoration: const InputDecoration(labelText: 'Description'),
                  ),
                  if (_error != null) ...[
                    const SizedBox(height: 12),
                    Text(_error!, style: TextStyle(color: Theme.of(context).colorScheme.error)),
                  ],
                ],
              ),
            ),
          ),
          Step(
            title: const Text('Photos'),
            isActive: _step == 1,
            state: StepState.indexed,
            content: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Wrap(
                  spacing: 8,
                  runSpacing: 8,
                  children: [
                    for (final image in _images)
                      Stack(
                        children: [
                          ClipRRect(
                            borderRadius: BorderRadius.circular(8),
                            child: Image.network(
                              image.url,
                              width: 90,
                              height: 90,
                              fit: BoxFit.cover,
                              errorBuilder: (context, error, stackTrace) => Container(
                                width: 90,
                                height: 90,
                                color: Theme.of(context).colorScheme.surfaceContainerHighest,
                                child: const Icon(Icons.broken_image_outlined),
                              ),
                            ),
                          ),
                          Positioned(
                            top: 2,
                            right: 2,
                            child: GestureDetector(
                              onTap: _busy ? null : () => _deleteImage(image.id),
                              child: const CircleAvatar(
                                radius: 11,
                                backgroundColor: Colors.black54,
                                child: Icon(Icons.close, size: 14, color: Colors.white),
                              ),
                            ),
                          ),
                        ],
                      ),
                    InkWell(
                      onTap: _busy ? null : _pickAndUpload,
                      borderRadius: BorderRadius.circular(8),
                      child: Container(
                        width: 90,
                        height: 90,
                        decoration: BoxDecoration(
                          color: Theme.of(context).colorScheme.surfaceContainerHighest,
                          borderRadius: BorderRadius.circular(8),
                        ),
                        child: const Icon(Icons.add_a_photo_outlined),
                      ),
                    ),
                  ],
                ),
                const SizedBox(height: 8),
                Text(
                  'Up to 10 photos · JPEG, PNG or WebP, 5MB max',
                  style: Theme.of(context).textTheme.bodySmall,
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}
