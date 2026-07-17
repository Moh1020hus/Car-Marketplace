import 'package:flutter/material.dart';
import 'package:image_picker/image_picker.dart';

import '../../api/api_client.dart';
import '../../haptics.dart';
import '../../l10n/api_error_messages.dart';
import '../../l10n/formatters.dart';
import '../../models/listing.dart';
import '../../models/vehicle_options.dart';
import '../../theme.dart';
import '../../widgets/listing_image.dart';
import 'listing_detail_screen.dart';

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
  bool _uploading = false;
  bool _autovalidate = false;
  String? _error;
  List<ListingImage> _images = [];

  bool get _isEditing => widget.listingId != null;

  /// Required detail fields keyed by label, with a validity test — drives the
  /// "N fields remaining" completeness hint on the submit control.
  Map<String, bool> get _requiredFieldStatus => {
        'الماركة': _makeController.text.trim().isNotEmpty,
        'الطراز': _modelController.text.trim().isNotEmpty,
        'سنة الصنع': int.tryParse(_yearController.text.trim()) != null,
        'المسافة المقطوعة':
            int.tryParse(_mileageController.text.trim()) != null,
        'السعر': double.tryParse(_priceController.text.trim()) != null,
        'المدينة': _cityController.text.trim().isNotEmpty,
      };

  int get _remainingRequired =>
      _requiredFieldStatus.values.where((ok) => !ok).length;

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
      setState(() => _error = localizedApiErrorWithReference(e));
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _loadImages() async {
    final json =
        await ApiClient.instance.get('/api/listings/$_listingId/images');
    setState(() {
      _images = (json as List<dynamic>)
          .map((item) => ListingImage.fromJson(item as Map<String, dynamic>))
          .toList();
    });
  }

  Future<void> _saveDetails() async {
    if (!_formKey.currentState!.validate()) {
      // Reveal inline errors from here on so the user sees what's missing.
      setState(() => _autovalidate = true);
      return;
    }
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
      await AppHaptics.light();
      if (_isEditing) {
        await ApiClient.instance.put('/api/listings/$_listingId', body: body);
        await _loadImages();
      } else {
        final json = await ApiClient.instance.post('/api/listings', body: body);
        _listingId = (json as Map<String, dynamic>)['id'] as int;
      }
      setState(() => _step = 1);
    } catch (e) {
      setState(() => _error = localizedApiErrorWithReference(e));
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _pickAndUpload() async {
    final picked = await ImagePicker().pickImage(
      source: ImageSource.gallery,
      imageQuality: 82,
      maxWidth: 1920,
      maxHeight: 1920,
    );
    if (picked == null) return;
    setState(() {
      _busy = true;
      _uploading = true;
    });
    try {
      final bytes = await picked.readAsBytes();
      await ApiClient.instance.uploadBytes(
        '/api/listings/$_listingId/images',
        fieldName: 'file',
        bytes: bytes,
        fileName: picked.name,
        contentType: _imageContentType(picked),
      );
      await _loadImages();
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text(localizedApiErrorWithReference(e))),
        );
      }
    } finally {
      if (mounted) {
        setState(() {
          _busy = false;
          _uploading = false;
        });
      }
    }
  }

  /// Persists a drag-reorder of the image tiles (backend #12:
  /// PUT /api/listings/{id}/images/order). Optimistic: the local order flips
  /// immediately and reverts if the server rejects it.
  Future<void> _reorderImages(int oldIndex, int newIndex) async {
    if (newIndex > oldIndex) newIndex -= 1;
    final previous = List<ListingImage>.from(_images);
    setState(() {
      final moved = _images.removeAt(oldIndex);
      _images.insert(newIndex, moved);
    });
    AppHaptics.selection();
    try {
      await ApiClient.instance.put(
        '/api/listings/$_listingId/images/order',
        body: {'imageIds': _images.map((i) => i.id).toList()},
      );
    } catch (e) {
      if (mounted) {
        setState(() => _images = previous);
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text(localizedApiErrorWithReference(e))),
        );
      }
    }
  }

  void _openSuccess() {
    final listingId = _listingId;
    if (listingId == null) {
      Navigator.of(context).pop(true);
      return;
    }
    Navigator.of(context).pushReplacement(
      MaterialPageRoute<void>(
        builder: (_) => _ListingPublishedScreen(listingId: listingId),
      ),
    );
  }

  String _imageContentType(XFile file) {
    final reportedType = file.mimeType?.toLowerCase();
    if (reportedType == 'image/jpeg' ||
        reportedType == 'image/png' ||
        reportedType == 'image/webp') {
      return reportedType!;
    }

    final name = file.name.toLowerCase();
    if (name.endsWith('.png')) return 'image/png';
    if (name.endsWith('.webp')) return 'image/webp';
    return 'image/jpeg';
  }

  Future<void> _deleteImage(int imageId) async {
    setState(() => _busy = true);
    try {
      await ApiClient.instance
          .delete('/api/listings/$_listingId/images/$imageId');
      await _loadImages();
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text(localizedApiErrorWithReference(e))),
        );
      }
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: Text(_isEditing ? 'تعديل الإعلان' : 'بيع سيارتك')),
      body: Stepper(
        currentStep: _step,
        controlsBuilder: (context, details) => Padding(
          padding: const EdgeInsets.only(top: 16),
          child: details.stepIndex == 0
              ? FilledButton(
                  onPressed: _busy ? null : _saveDetails,
                  child: _busy
                      ? const SizedBox(
                          width: 18,
                          height: 18,
                          child: CircularProgressIndicator(strokeWidth: 2))
                      : const Text('متابعة'),
                )
              : FilledButton.icon(
                  onPressed: _openSuccess,
                  icon: const Icon(Icons.check_rounded),
                  label: const Text('نشر الإعلان'),
                ),
        ),
        onStepTapped: (i) {
          if (i == 0 || _listingId != null) setState(() => _step = i);
        },
        steps: [
          Step(
            title: const Text('التفاصيل'),
            isActive: _step == 0,
            state: _step > 0 ? StepState.complete : StepState.indexed,
            content: Form(
              key: _formKey,
              autovalidateMode: _autovalidate
                  ? AutovalidateMode.onUserInteraction
                  : AutovalidateMode.disabled,
              child: Column(
                children: [
                  Row(
                    children: [
                      Expanded(
                        child: TextFormField(
                          controller: _makeController,
                          decoration:
                              const InputDecoration(labelText: 'الماركة'),
                          onChanged: (_) => setState(() {}),
                          validator: (v) =>
                              (v == null || v.trim().isEmpty) ? 'مطلوب' : null,
                        ),
                      ),
                      const SizedBox(width: 12),
                      Expanded(
                        child: TextFormField(
                          controller: _modelController,
                          decoration:
                              const InputDecoration(labelText: 'الطراز'),
                          onChanged: (_) => setState(() {}),
                          validator: (v) =>
                              (v == null || v.trim().isEmpty) ? 'مطلوب' : null,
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
                          decoration:
                              const InputDecoration(labelText: 'سنة الصنع'),
                          onChanged: (_) => setState(() {}),
                          validator: (v) =>
                              (v == null || int.tryParse(v) == null)
                                  ? 'قيمة غير صالحة'
                                  : null,
                        ),
                      ),
                      const SizedBox(width: 12),
                      Expanded(
                        child: TextFormField(
                          controller: _mileageController,
                          keyboardType: TextInputType.number,
                          decoration: const InputDecoration(
                            labelText: 'المسافة المقطوعة (كم)',
                          ),
                          onChanged: (_) => setState(() {}),
                          validator: (v) =>
                              (v == null || int.tryParse(v) == null)
                                  ? 'قيمة غير صالحة'
                                  : null,
                        ),
                      ),
                    ],
                  ),
                  const SizedBox(height: 12),
                  TextFormField(
                    controller: _priceController,
                    keyboardType:
                        const TextInputType.numberWithOptions(decimal: true),
                    decoration:
                        const InputDecoration(labelText: 'السعر (دولار)'),
                    onChanged: (_) => setState(() {}),
                    validator: (v) => (v == null || double.tryParse(v) == null)
                        ? 'قيمة غير صالحة'
                        : null,
                  ),
                  const SizedBox(height: 12),
                  TextFormField(
                    controller: _cityController,
                    decoration: const InputDecoration(labelText: 'المدينة'),
                    onChanged: (_) => setState(() {}),
                    validator: (v) =>
                        (v == null || v.trim().isEmpty) ? 'مطلوب' : null,
                  ),
                  const SizedBox(height: 12),
                  Row(
                    children: [
                      Expanded(
                        child: DropdownButtonFormField<String>(
                          value: _condition,
                          isExpanded: true,
                          decoration:
                              const InputDecoration(labelText: 'الحالة'),
                          items: conditionOptions
                              .map((v) => DropdownMenuItem(
                                  value: v, child: Text(titleCase(v))))
                              .toList(),
                          onChanged: (v) => setState(() => _condition = v),
                        ),
                      ),
                      const SizedBox(width: 12),
                      Expanded(
                        child: DropdownButtonFormField<String>(
                          value: _fuelType,
                          isExpanded: true,
                          decoration:
                              const InputDecoration(labelText: 'نوع الوقود'),
                          items: fuelTypeOptions
                              .map((v) => DropdownMenuItem(
                                  value: v, child: Text(titleCase(v))))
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
                          isExpanded: true,
                          decoration:
                              const InputDecoration(labelText: 'ناقل الحركة'),
                          items: transmissionOptions
                              .map((v) => DropdownMenuItem(
                                  value: v, child: Text(titleCase(v))))
                              .toList(),
                          onChanged: (v) => setState(() => _transmission = v),
                        ),
                      ),
                      const SizedBox(width: 12),
                      Expanded(
                        child: DropdownButtonFormField<String>(
                          value: _bodyType,
                          isExpanded: true,
                          decoration:
                              const InputDecoration(labelText: 'نوع الهيكل'),
                          items: bodyTypeOptions
                              .map((v) => DropdownMenuItem(
                                  value: v, child: Text(titleCase(v))))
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
                    decoration: const InputDecoration(labelText: 'الوصف'),
                  ),
                  if (_error != null) ...[
                    const SizedBox(height: 12),
                    Text(_error!,
                        style: TextStyle(
                            color: Theme.of(context).colorScheme.error)),
                  ],
                  const SizedBox(height: 14),
                  _CompletenessHint(remaining: _remainingRequired),
                ],
              ),
            ),
          ),
          Step(
            title: const Text('الصور'),
            isActive: _step == 1,
            state: StepState.indexed,
            content: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                if (_images.length > 1)
                  Padding(
                    padding: const EdgeInsets.only(bottom: 8),
                    child: Text(
                      'اسحب لإعادة الترتيب • الصورة الأولى هي الغلاف',
                      style: Theme.of(context).textTheme.bodySmall?.copyWith(
                            color: AppSemantics.of(context).emphasisMedium,
                          ),
                    ),
                  ),
                SizedBox(
                  height: 104,
                  child: ReorderableListView.builder(
                    scrollDirection: Axis.horizontal,
                    buildDefaultDragHandles: false,
                    padding: const EdgeInsets.symmetric(vertical: 4),
                    itemCount: _images.length,
                    onReorder: _reorderImages,
                    footer: Padding(
                      key: const ValueKey('addPhoto'),
                      padding: const EdgeInsetsDirectional.only(start: 8),
                      child: _AddPhotoTile(
                        onTap: _busy ? null : _pickAndUpload,
                        uploading: _uploading,
                      ),
                    ),
                    itemBuilder: (context, index) {
                      final image = _images[index];
                      return Padding(
                        key: ValueKey(image.id),
                        padding: const EdgeInsetsDirectional.only(end: 8),
                        child: ReorderableDragStartListener(
                          index: index,
                          child: _ImageTile(
                            image: image,
                            isCover: index == 0,
                            onDelete:
                                _busy ? null : () => _deleteImage(image.id),
                          ),
                        ),
                      );
                    },
                  ),
                ),
                const SizedBox(height: 8),
                Text(
                  'حتى 10 صور • JPEG أو PNG أو WebP • يتم ضغط الصور وتحسينها تلقائياً',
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

/// Inline banner summarizing how many required fields are still missing, or
/// confirming the details are complete.
class _CompletenessHint extends StatelessWidget {
  final int remaining;

  const _CompletenessHint({required this.remaining});

  @override
  Widget build(BuildContext context) {
    final semantics = AppSemantics.of(context);
    final complete = remaining == 0;
    final color = complete ? semantics.success : semantics.warning;
    return Row(
      children: [
        Icon(
          complete
              ? Icons.check_circle_rounded
              : Icons.info_outline_rounded,
          size: 18,
          color: color,
        ),
        const SizedBox(width: 8),
        Expanded(
          child: Text(
            complete
                ? 'كل الحقول المطلوبة مكتملة'
                : '${toArabicDigits('$remaining')} حقول متبقية',
            style: Theme.of(context)
                .textTheme
                .bodySmall
                ?.copyWith(color: color),
          ),
        ),
      ],
    );
  }
}

/// A single uploaded-image tile with a cover badge on the first image and a
/// delete affordance.
class _ImageTile extends StatelessWidget {
  final ListingImage image;
  final bool isCover;
  final VoidCallback? onDelete;

  const _ImageTile({
    required this.image,
    required this.isCover,
    required this.onDelete,
  });

  @override
  Widget build(BuildContext context) {
    return SizedBox(
      width: 90,
      height: 90,
      child: Stack(
        children: [
          ClipRRect(
            borderRadius: BorderRadius.circular(AppRadii.image),
            child: ListingPhoto(
              url: image.url,
              width: 90,
              height: 90,
              memCacheWidth: ListingPhotoSizes.rowThumb,
            ),
          ),
          if (isCover)
            PositionedDirectional(
              start: 4,
              bottom: 4,
              child: Container(
                padding:
                    const EdgeInsets.symmetric(horizontal: 6, vertical: 2),
                decoration: BoxDecoration(
                  color: Colors.black.withOpacity(0.64),
                  borderRadius: BorderRadius.circular(AppRadii.badge),
                  border: Border.all(color: AppColors.champagne, width: 0.7),
                ),
                child: const Text(
                  'الغلاف',
                  style: TextStyle(
                    color: AppColors.champagne,
                    fontSize: 10,
                    fontWeight: FontWeight.w600,
                  ),
                ),
              ),
            ),
          PositionedDirectional(
            top: 2,
            end: 2,
            child: GestureDetector(
              onTap: onDelete,
              child: const CircleAvatar(
                radius: 11,
                backgroundColor: Colors.black54,
                child: Icon(Icons.close, size: 14, color: Colors.white),
              ),
            ),
          ),
        ],
      ),
    );
  }
}

/// The "add a photo" tile; shows a spinner while an upload is in flight.
class _AddPhotoTile extends StatelessWidget {
  final VoidCallback? onTap;
  final bool uploading;

  const _AddPhotoTile({required this.onTap, required this.uploading});

  @override
  Widget build(BuildContext context) {
    return InkWell(
      onTap: onTap,
      borderRadius: BorderRadius.circular(AppRadii.image),
      child: Container(
        width: 90,
        height: 90,
        decoration: BoxDecoration(
          color: Theme.of(context).colorScheme.surfaceContainerHighest,
          borderRadius: BorderRadius.circular(AppRadii.image),
        ),
        child: uploading
            ? const Center(
                child: SizedBox(
                  width: 22,
                  height: 22,
                  child: CircularProgressIndicator(strokeWidth: 2),
                ),
              )
            : const Icon(Icons.add_a_photo_outlined),
      ),
    );
  }
}

/// Post-publish confirmation with a CTA to view the fresh listing.
class _ListingPublishedScreen extends StatelessWidget {
  final int listingId;

  const _ListingPublishedScreen({required this.listingId});

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(),
      body: Center(
        child: Padding(
          padding: const EdgeInsets.all(24),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              Icon(
                Icons.check_circle_rounded,
                size: 72,
                color: AppSemantics.of(context).success,
              ),
              const SizedBox(height: 20),
              Text(
                'تم نشر إعلانك',
                style: Theme.of(context).textTheme.headlineSmall,
                textAlign: TextAlign.center,
              ),
              const SizedBox(height: 10),
              Text(
                'إعلانك ظاهر الآن للمشترين. يمكنك عرضه أو الرجوع إلى إعلاناتك.',
                style: Theme.of(context).textTheme.bodyMedium?.copyWith(
                      color: AppSemantics.of(context).emphasisMedium,
                    ),
                textAlign: TextAlign.center,
              ),
              const SizedBox(height: 24),
              SizedBox(
                width: 260,
                child: FilledButton.icon(
                  onPressed: () => Navigator.of(context).push(
                    MaterialPageRoute<void>(
                      builder: (_) =>
                          ListingDetailScreen(listingId: listingId),
                    ),
                  ),
                  icon: const Icon(Icons.visibility_outlined),
                  label: const Text('عرض الإعلان'),
                ),
              ),
              const SizedBox(height: 10),
              SizedBox(
                width: 260,
                child: OutlinedButton(
                  onPressed: () => Navigator.of(context).pop(),
                  child: const Text('تم'),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
