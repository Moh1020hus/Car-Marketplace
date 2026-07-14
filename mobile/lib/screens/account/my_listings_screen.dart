import 'package:flutter/material.dart';

import '../../api/api_client.dart';
import '../../models/listing.dart';
import '../listing/add_edit_listing_screen.dart';
import '../listing/listing_detail_screen.dart';

class MyListingsScreen extends StatefulWidget {
  const MyListingsScreen({super.key});

  @override
  State<MyListingsScreen> createState() => _MyListingsScreenState();
}

class _MyListingsScreenState extends State<MyListingsScreen> {
  late Future<List<Listing>> _future;

  @override
  void initState() {
    super.initState();
    _future = _load();
  }

  Future<List<Listing>> _load() async {
    final body = await ApiClient.instance.get('/api/listings/mine');
    final content = (body as Map<String, dynamic>)['content'] as List<dynamic>;
    return content.map((item) => Listing.fromJson(item as Map<String, dynamic>)).toList();
  }

  Future<void> _refresh() async {
    setState(() {
      _future = _load();
    });
    await _future;
  }

  Future<void> _act(Future<void> Function() action) async {
    try {
      await action();
      await _refresh();
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text('$e')));
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('My Listings')),
      body: RefreshIndicator(
        onRefresh: _refresh,
        child: FutureBuilder<List<Listing>>(
          future: _future,
          builder: (context, snapshot) {
            if (snapshot.connectionState == ConnectionState.waiting) {
              return const Center(child: CircularProgressIndicator());
            }
            if (snapshot.hasError) {
              return ListView(
                children: [
                  const SizedBox(height: 80),
                  Center(child: Text('${snapshot.error}')),
                ],
              );
            }
            final listings = snapshot.data ?? [];
            if (listings.isEmpty) {
              return ListView(
                children: const [
                  SizedBox(height: 80),
                  Center(child: Text("You haven't posted any listings yet.")),
                ],
              );
            }
            return ListView.separated(
              padding: const EdgeInsets.all(16),
              itemCount: listings.length,
              separatorBuilder: (_, __) => const SizedBox(height: 10),
              itemBuilder: (context, index) => _MyListingCard(
                listing: listings[index],
                onEdit: () async {
                  final changed = await Navigator.of(context).push<bool>(
                    MaterialPageRoute(
                      builder: (_) => AddEditListingScreen(listingId: listings[index].id),
                    ),
                  );
                  if (changed == true) _refresh();
                },
                onMarkSold: () => _act(
                  () => ApiClient.instance.post('/api/listings/${listings[index].id}/mark-sold'),
                ),
                onBoost: () => _act(
                  () => ApiClient.instance.post('/api/listings/${listings[index].id}/boost'),
                ),
                onDelete: () => _act(
                  () => ApiClient.instance.delete('/api/listings/${listings[index].id}'),
                ),
              ),
            );
          },
        ),
      ),
    );
  }
}

class _MyListingCard extends StatelessWidget {
  final Listing listing;
  final VoidCallback onEdit;
  final VoidCallback onMarkSold;
  final VoidCallback onBoost;
  final VoidCallback onDelete;

  const _MyListingCard({
    required this.listing,
    required this.onEdit,
    required this.onMarkSold,
    required this.onBoost,
    required this.onDelete,
  });

  @override
  Widget build(BuildContext context) {
    return Card(
      clipBehavior: Clip.antiAlias,
      child: InkWell(
        onTap: () => Navigator.of(context).push(
          MaterialPageRoute(builder: (_) => ListingDetailScreen(listingId: listing.id)),
        ),
        child: Padding(
          padding: const EdgeInsets.all(12),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Row(
                children: [
                  Expanded(
                    child: Text(
                      '${listing.year} ${listing.make} ${listing.model}',
                      style: Theme.of(context).textTheme.titleMedium,
                    ),
                  ),
                  if (listing.boosted) const Icon(Icons.bolt, color: Colors.amber, size: 20),
                ],
              ),
              const SizedBox(height: 4),
              Text('\$${listing.priceUsd} · ${listing.city}'),
              const SizedBox(height: 8),
              Chip(
                label: Text(listing.status),
                visualDensity: VisualDensity.compact,
                materialTapTargetSize: MaterialTapTargetSize.shrinkWrap,
              ),
              const SizedBox(height: 8),
              Wrap(
                spacing: 8,
                children: [
                  if (listing.status == 'ACTIVE') ...[
                    OutlinedButton(onPressed: onEdit, child: const Text('Edit')),
                    OutlinedButton(onPressed: onMarkSold, child: const Text('Mark sold')),
                    OutlinedButton(onPressed: listing.boosted ? null : onBoost, child: const Text('Boost')),
                  ],
                  OutlinedButton(
                    onPressed: () => _confirmDelete(context),
                    style: OutlinedButton.styleFrom(foregroundColor: Theme.of(context).colorScheme.error),
                    child: const Text('Delete'),
                  ),
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }

  void _confirmDelete(BuildContext context) {
    showDialog(
      context: context,
      builder: (dialogContext) => AlertDialog(
        title: const Text('Delete listing?'),
        content: Text('This will permanently delete ${listing.year} ${listing.make} ${listing.model}.'),
        actions: [
          TextButton(onPressed: () => Navigator.pop(dialogContext), child: const Text('Cancel')),
          TextButton(
            onPressed: () {
              Navigator.pop(dialogContext);
              onDelete();
            },
            child: const Text('Delete'),
          ),
        ],
      ),
    );
  }
}
