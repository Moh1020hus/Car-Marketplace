import 'package:flutter/material.dart';

import '../../api/api_client.dart';
import '../../models/listing.dart';
import '../../widgets/listing_card.dart';
import '../messages/inbox_screen.dart';
import '../search/search_screen.dart';

class HomeTab extends StatefulWidget {
  const HomeTab({super.key});

  @override
  State<HomeTab> createState() => _HomeTabState();
}

class _HomeTabState extends State<HomeTab> {
  late Future<List<Listing>> _listingsFuture;

  @override
  void initState() {
    super.initState();
    _listingsFuture = _fetchListings();
  }

  bool _personalized = false;

  Future<List<Listing>> _fetchListings() async {
    _personalized = await ApiClient.instance.isLoggedIn;
    final body = await ApiClient.instance.get(_personalized ? '/api/listings/recommended' : '/api/listings');
    final content = (body as Map<String, dynamic>)['content'] as List<dynamic>;
    return content.map((item) => Listing.fromJson(item as Map<String, dynamic>)).toList();
  }

  Future<void> _refresh() async {
    setState(() {
      _listingsFuture = _fetchListings();
    });
    await _listingsFuture;
  }

  Future<int> _unreadCount() async {
    if (!await ApiClient.instance.isLoggedIn) return 0;
    try {
      final body = await ApiClient.instance.get('/api/conversations', query: {'size': 100});
      final content = (body as Map<String, dynamic>)['content'] as List<dynamic>;
      return content.fold<int>(0, (sum, item) => sum + ((item as Map<String, dynamic>)['unreadCount'] as int));
    } catch (_) {
      return 0;
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: const Text('Souq Sayarat'),
        actions: [
          FutureBuilder<int>(
            future: _unreadCount(),
            builder: (context, snapshot) {
              final unread = snapshot.data ?? 0;
              return IconButton(
                icon: Badge(
                  label: Text('$unread'),
                  isLabelVisible: unread > 0,
                  child: const Icon(Icons.chat_bubble_outline),
                ),
                onPressed: () => Navigator.of(context).push(
                  MaterialPageRoute(builder: (_) => const InboxScreen()),
                ),
              );
            },
          ),
          const SizedBox(width: 8),
        ],
      ),
      body: RefreshIndicator(
        onRefresh: _refresh,
        child: FutureBuilder<List<Listing>>(
          future: _listingsFuture,
          builder: (context, snapshot) {
            if (snapshot.connectionState == ConnectionState.waiting) {
              return const Center(child: CircularProgressIndicator());
            }
            if (snapshot.hasError) {
              return ListView(
                children: [
                  const SizedBox(height: 120),
                  Icon(Icons.error_outline, size: 48, color: Colors.red.shade300),
                  const SizedBox(height: 12),
                  Center(
                    child: Padding(
                      padding: const EdgeInsets.symmetric(horizontal: 24),
                      child: Text(
                        'Could not reach the backend:\n${snapshot.error}',
                        textAlign: TextAlign.center,
                      ),
                    ),
                  ),
                ],
              );
            }
            final listings = snapshot.data ?? [];
            final boosted = listings.where((l) => l.boosted).toList();

            return ListView(
              padding: const EdgeInsets.only(bottom: 16),
              children: [
                Padding(
                  padding: const EdgeInsets.fromLTRB(16, 8, 16, 8),
                  child: _SearchBarStub(
                    onTap: () => Navigator.of(context).push(
                      MaterialPageRoute(builder: (_) => const SearchScreen()),
                    ),
                  ),
                ),
                if (boosted.isNotEmpty) ...[
                  const Padding(
                    padding: EdgeInsets.fromLTRB(16, 8, 16, 8),
                    child: Text('Featured', style: TextStyle(fontWeight: FontWeight.w700, fontSize: 16)),
                  ),
                  SizedBox(
                    height: 190,
                    child: ListView.separated(
                      scrollDirection: Axis.horizontal,
                      padding: const EdgeInsets.symmetric(horizontal: 16),
                      itemCount: boosted.length,
                      separatorBuilder: (_, __) => const SizedBox(width: 10),
                      itemBuilder: (context, index) {
                        final listing = boosted[index];
                        return SizedBox(width: 260, child: ListingCard(listing: listing));
                      },
                    ),
                  ),
                  const SizedBox(height: 8),
                ],
                Padding(
                  padding: const EdgeInsets.fromLTRB(16, 8, 16, 8),
                  child: Text(
                    _personalized ? 'Recommended for you' : 'Recent listings',
                    style: const TextStyle(fontWeight: FontWeight.w700, fontSize: 16),
                  ),
                ),
                if (listings.isEmpty)
                  const Padding(
                    padding: EdgeInsets.symmetric(vertical: 48),
                    child: Center(child: Text('No listings yet.')),
                  )
                else
                  Padding(
                    padding: const EdgeInsets.symmetric(horizontal: 16),
                    child: Column(
                      children: [
                        for (final listing in listings) ...[
                          ListingCard(listing: listing),
                          const SizedBox(height: 10),
                        ],
                      ],
                    ),
                  ),
              ],
            );
          },
        ),
      ),
    );
  }
}

class _SearchBarStub extends StatelessWidget {
  final VoidCallback onTap;

  const _SearchBarStub({required this.onTap});

  @override
  Widget build(BuildContext context) {
    return Material(
      color: Theme.of(context).colorScheme.surfaceContainerHighest,
      borderRadius: BorderRadius.circular(12),
      child: InkWell(
        borderRadius: BorderRadius.circular(12),
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 14),
          child: Row(
            children: [
              Icon(Icons.search, color: Theme.of(context).colorScheme.outline),
              const SizedBox(width: 10),
              Text(
                'Search make, model, city...',
                style: TextStyle(color: Theme.of(context).colorScheme.outline),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
