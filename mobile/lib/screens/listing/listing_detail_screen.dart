import 'package:flutter/material.dart';
import 'package:url_launcher/url_launcher.dart';

import '../../api/api_client.dart';
import '../../models/dealer.dart';
import '../../models/listing.dart';
import '../../models/vehicle_options.dart';
import '../../widgets/listing_card.dart';

class ListingDetailScreen extends StatefulWidget {
  final int listingId;

  const ListingDetailScreen({super.key, required this.listingId});

  @override
  State<ListingDetailScreen> createState() => _ListingDetailScreenState();
}

class _ListingDetailData {
  final ListingDetail detail;
  final List<ListingImage> images;
  final Dealer seller;
  final List<Listing> similar;

  _ListingDetailData({
    required this.detail,
    required this.images,
    required this.seller,
    required this.similar,
  });
}

class _ListingDetailScreenState extends State<ListingDetailScreen> {
  late Future<_ListingDetailData> _detailFuture;
  final _pageController = PageController();
  int _imagePage = 0;
  bool _saved = false;
  bool _busy = false;

  @override
  void initState() {
    super.initState();
    _detailFuture = _fetchDetail();
  }

  @override
  void dispose() {
    _pageController.dispose();
    super.dispose();
  }

  Future<_ListingDetailData> _fetchDetail() async {
    final detailJson = await ApiClient.instance.get('/api/listings/${widget.listingId}');
    final detail = ListingDetail.fromJson(detailJson as Map<String, dynamic>);

    final imagesJson = await ApiClient.instance.get('/api/listings/${widget.listingId}/images');
    final images = (imagesJson as List<dynamic>)
        .map((item) => ListingImage.fromJson(item as Map<String, dynamic>))
        .toList();

    final dealerJson = await ApiClient.instance.get('/api/dealers/${detail.dealerId}');
    final seller = Dealer.fromJson(dealerJson as Map<String, dynamic>);

    final similarJson = await ApiClient.instance.get('/api/listings', query: {
      'make': detail.make,
      'size': 8,
    });
    final similarContent = (similarJson as Map<String, dynamic>)['content'] as List<dynamic>;
    final similar = similarContent
        .map((item) => Listing.fromJson(item as Map<String, dynamic>))
        .where((listing) => listing.id != detail.id)
        .toList();

    return _ListingDetailData(detail: detail, images: images, seller: seller, similar: similar);
  }

  Future<void> _toggleSave() async {
    if (!await ApiClient.instance.isLoggedIn) {
      if (mounted) _promptLogin();
      return;
    }
    setState(() => _busy = true);
    try {
      if (_saved) {
        await ApiClient.instance.delete('/api/saved-listings/${widget.listingId}');
      } else {
        await ApiClient.instance.post('/api/saved-listings/${widget.listingId}');
      }
      setState(() => _saved = !_saved);
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text('$e')));
      }
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _contactDealer() async {
    if (!await ApiClient.instance.isLoggedIn) {
      if (mounted) _promptLogin();
      return;
    }
    final message = await _askMessage();
    if (message == null || message.trim().isEmpty) return;
    try {
      await ApiClient.instance.post(
        '/api/listings/${widget.listingId}/conversations',
        body: {'message': message.trim()},
      );
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(content: Text('Message sent — check your Inbox')),
        );
      }
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text('$e')));
      }
    }
  }

  Future<void> _callSeller(String phone) async {
    final uri = Uri(scheme: 'tel', path: phone);
    if (!await launchUrl(uri)) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text('Could not start a call to $phone')),
        );
      }
    }
  }

  Future<String?> _askMessage() {
    final controller = TextEditingController(text: "Hi, is this still available?");
    return showDialog<String>(
      context: context,
      builder: (dialogContext) => AlertDialog(
        title: const Text('Message the dealer'),
        content: TextField(
          controller: controller,
          maxLines: 3,
          autofocus: true,
          decoration: const InputDecoration(border: OutlineInputBorder()),
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(dialogContext),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(dialogContext, controller.text),
            child: const Text('Send'),
          ),
        ],
      ),
    );
  }

  void _promptLogin() {
    ScaffoldMessenger.of(context).showSnackBar(
      const SnackBar(content: Text('Log in from the Account tab first')),
    );
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Listing details')),
      body: FutureBuilder<_ListingDetailData>(
        future: _detailFuture,
        builder: (context, snapshot) {
          if (snapshot.connectionState == ConnectionState.waiting) {
            return const Center(child: CircularProgressIndicator());
          }
          if (snapshot.hasError) {
            return Center(
              child: Padding(
                padding: const EdgeInsets.all(24),
                child: Text('Could not load listing:\n${snapshot.error}'),
              ),
            );
          }
          final data = snapshot.data!;
          final detail = data.detail;
          return Stack(
            children: [
              ListView(
                padding: const EdgeInsets.only(bottom: 96),
                children: [
                  _buildGallery(data.images),
                  Padding(
                    padding: const EdgeInsets.fromLTRB(16, 16, 16, 0),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Row(
                          children: [
                            Expanded(
                              child: Text(
                                '${detail.year} ${detail.make} ${detail.model}',
                                style: Theme.of(context).textTheme.headlineSmall,
                              ),
                            ),
                            if (detail.boosted)
                              const Icon(Icons.bolt, color: Colors.amber, size: 26),
                          ],
                        ),
                        const SizedBox(height: 8),
                        Text(
                          '\$${detail.priceUsd}',
                          style: Theme.of(context).textTheme.headlineMedium?.copyWith(
                                fontWeight: FontWeight.w800,
                                color: Theme.of(context).colorScheme.primary,
                              ),
                        ),
                        const SizedBox(height: 8),
                        Row(
                          children: [
                            Icon(Icons.location_on_outlined,
                                size: 18, color: Theme.of(context).colorScheme.outline),
                            const SizedBox(width: 4),
                            Text(detail.city, style: Theme.of(context).textTheme.bodyMedium),
                            const SizedBox(width: 12),
                            Chip(
                              label: Text(detail.status),
                              visualDensity: VisualDensity.compact,
                              materialTapTargetSize: MaterialTapTargetSize.shrinkWrap,
                            ),
                          ],
                        ),
                      ],
                    ),
                  ),
                  const Padding(
                    padding: EdgeInsets.fromLTRB(16, 20, 16, 8),
                    child: Divider(height: 1),
                  ),
                  _buildQuickSpecs(detail),
                  if (detail.description != null && detail.description!.isNotEmpty)
                    _Section(
                      icon: Icons.notes,
                      title: 'Vehicle description',
                      child: Text(detail.description!, style: Theme.of(context).textTheme.bodyLarge),
                    ),
                  _Section(
                    icon: Icons.storefront_outlined,
                    title: 'Seller',
                    child: _SellerCard(seller: data.seller, onCall: _callSeller),
                  ),
                  if (data.similar.isNotEmpty)
                    _Section(
                      icon: Icons.directions_car_outlined,
                      title: 'Similar vehicles',
                      padHorizontal: false,
                      child: SizedBox(
                        height: 190,
                        child: ListView.separated(
                          scrollDirection: Axis.horizontal,
                          padding: const EdgeInsets.symmetric(horizontal: 16),
                          itemCount: data.similar.length,
                          separatorBuilder: (_, __) => const SizedBox(width: 10),
                          itemBuilder: (context, index) {
                            final listing = data.similar[index];
                            return SizedBox(
                              width: 260,
                              child: ListingCard(
                                listing: listing,
                                onTap: () {
                                  Navigator.of(context).pushReplacement(
                                    MaterialPageRoute(
                                      builder: (_) => ListingDetailScreen(listingId: listing.id),
                                    ),
                                  );
                                },
                              ),
                            );
                          },
                        ),
                      ),
                    ),
                ],
              ),
              Positioned(
                left: 16,
                right: 16,
                bottom: 16,
                child: Row(
                  children: [
                    IconButton.filledTonal(
                      onPressed: _busy ? null : _toggleSave,
                      icon: Icon(_saved ? Icons.favorite : Icons.favorite_border),
                    ),
                    const SizedBox(width: 12),
                    Expanded(
                      child: FilledButton.icon(
                        onPressed: _contactDealer,
                        icon: const Icon(Icons.chat_bubble_outline),
                        label: const Text('Contact dealer'),
                      ),
                    ),
                  ],
                ),
              ),
            ],
          );
        },
      ),
    );
  }

  Widget _buildGallery(List<ListingImage> images) {
    if (images.isEmpty) {
      return Container(
        height: 260,
        color: Theme.of(context).colorScheme.surfaceContainerHighest,
        child: const Center(child: Icon(Icons.directions_car, size: 64)),
      );
    }
    return SizedBox(
      height: 260,
      child: Stack(
        children: [
          PageView.builder(
            controller: _pageController,
            itemCount: images.length,
            onPageChanged: (i) => setState(() => _imagePage = i),
            itemBuilder: (context, index) => Image.network(
              images[index].url,
              fit: BoxFit.cover,
              width: double.infinity,
              errorBuilder: (context, error, stackTrace) => Container(
                color: Theme.of(context).colorScheme.surfaceContainerHighest,
                child: const Center(child: Icon(Icons.broken_image_outlined, size: 48)),
              ),
            ),
          ),
          if (images.length > 1)
            Positioned(
              right: 12,
              bottom: 12,
              child: Container(
                padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
                decoration: BoxDecoration(
                  color: Colors.black54,
                  borderRadius: BorderRadius.circular(12),
                ),
                child: Text(
                  '${_imagePage + 1}/${images.length}',
                  style: const TextStyle(color: Colors.white, fontSize: 12),
                ),
              ),
            ),
        ],
      ),
    );
  }

  Widget _buildQuickSpecs(ListingDetail detail) {
    final specs = <(IconData, String, String)>[
      if (detail.mileageKm != null) (Icons.speed, 'Mileage', '${detail.mileageKm} km'),
      (Icons.calendar_today_outlined, 'Year', '${detail.year}'),
      if (detail.fuelType != null) (Icons.local_gas_station_outlined, 'Fuel type', titleCase(detail.fuelType!)),
      if (detail.transmission != null) (Icons.settings_outlined, 'Transmission', titleCase(detail.transmission!)),
      if (detail.bodyType != null) (Icons.directions_car_outlined, 'Body type', titleCase(detail.bodyType!)),
      if (detail.condition != null) (Icons.verified_outlined, 'Condition', titleCase(detail.condition!)),
    ];
    if (specs.isEmpty) return const SizedBox.shrink();

    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 8, 16, 8),
      child: GridView.count(
        crossAxisCount: 2,
        shrinkWrap: true,
        physics: const NeverScrollableScrollPhysics(),
        childAspectRatio: 3.6,
        mainAxisSpacing: 4,
        crossAxisSpacing: 4,
        children: [
          for (final (icon, label, value) in specs) _SpecTile(icon: icon, label: label, value: value),
        ],
      ),
    );
  }
}

class _SpecTile extends StatelessWidget {
  final IconData icon;
  final String label;
  final String value;

  const _SpecTile({required this.icon, required this.label, required this.value});

  @override
  Widget build(BuildContext context) {
    return Row(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Icon(icon, size: 20, color: Theme.of(context).colorScheme.outline),
        const SizedBox(width: 8),
        Expanded(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(label, style: Theme.of(context).textTheme.bodySmall),
              Text(value, style: Theme.of(context).textTheme.bodyMedium?.copyWith(fontWeight: FontWeight.w600)),
            ],
          ),
        ),
      ],
    );
  }
}

class _Section extends StatelessWidget {
  final IconData icon;
  final String title;
  final Widget child;
  final bool padHorizontal;

  const _Section({
    required this.icon,
    required this.title,
    required this.child,
    this.padHorizontal = true,
  });

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.only(top: 20),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 0, 16, 10),
            child: Row(
              children: [
                Icon(icon, size: 20, color: Theme.of(context).colorScheme.outline),
                const SizedBox(width: 8),
                Text(title, style: Theme.of(context).textTheme.titleMedium),
              ],
            ),
          ),
          Padding(
            padding: EdgeInsets.symmetric(horizontal: padHorizontal ? 16 : 0),
            child: child,
          ),
        ],
      ),
    );
  }
}

class _SellerCard extends StatelessWidget {
  final Dealer seller;
  final void Function(String phone) onCall;

  const _SellerCard({required this.seller, required this.onCall});

  @override
  Widget build(BuildContext context) {
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(14),
        child: Row(
          children: [
            CircleAvatar(
              radius: 24,
              child: Text(seller.name.isNotEmpty ? seller.name[0].toUpperCase() : '?'),
            ),
            const SizedBox(width: 14),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(seller.name, style: Theme.of(context).textTheme.titleSmall),
                  const SizedBox(height: 2),
                  Text(seller.city, style: Theme.of(context).textTheme.bodySmall),
                  Text(
                    'Member since ${seller.createdAt.year}',
                    style: Theme.of(context).textTheme.bodySmall,
                  ),
                ],
              ),
            ),
            OutlinedButton.icon(
              onPressed: () => onCall(seller.phone),
              icon: const Icon(Icons.call, size: 16),
              label: const Text('Call'),
            ),
          ],
        ),
      ),
    );
  }
}
