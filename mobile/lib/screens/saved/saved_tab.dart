import 'package:flutter/material.dart';

import '../../api/api_client.dart';
import '../../models/listing.dart';
import '../../widgets/listing_card.dart';
import '../auth/login_screen.dart';

class SavedTab extends StatefulWidget {
  const SavedTab({super.key});

  @override
  State<SavedTab> createState() => _SavedTabState();
}

class _SavedTabState extends State<SavedTab> {
  late Future<List<Listing>?> _future;

  @override
  void initState() {
    super.initState();
    _future = _load();
  }

  Future<List<Listing>?> _load() async {
    if (!await ApiClient.instance.isLoggedIn) return null;
    final body = await ApiClient.instance.get('/api/saved-listings');
    final content = (body as Map<String, dynamic>)['content'] as List<dynamic>;
    return content
        .map((item) => Listing.fromJson((item as Map<String, dynamic>)['listing'] as Map<String, dynamic>))
        .toList();
  }

  Future<void> _refresh() async {
    setState(() {
      _future = _load();
    });
    await _future;
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Saved')),
      body: FutureBuilder<List<Listing>?>(
        future: _future,
        builder: (context, snapshot) {
          if (snapshot.connectionState == ConnectionState.waiting) {
            return const Center(child: CircularProgressIndicator());
          }
          final listings = snapshot.data;
          if (listings == null) {
            return _LoggedOutPrompt(onLoggedIn: _refresh);
          }
          if (listings.isEmpty) {
            return const Center(child: Text('No saved listings yet.'));
          }
          return RefreshIndicator(
            onRefresh: _refresh,
            child: ListView(
              padding: const EdgeInsets.all(16),
              children: [
                for (final listing in listings) ...[
                  ListingCard(listing: listing),
                  const SizedBox(height: 10),
                ],
              ],
            ),
          );
        },
      ),
    );
  }
}

class _LoggedOutPrompt extends StatelessWidget {
  final VoidCallback onLoggedIn;

  const _LoggedOutPrompt({required this.onLoggedIn});

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Padding(
        padding: const EdgeInsets.all(24),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Icon(Icons.favorite_border, size: 48, color: Theme.of(context).colorScheme.outline),
            const SizedBox(height: 12),
            const Text('Log in to see your saved listings', textAlign: TextAlign.center),
            const SizedBox(height: 16),
            FilledButton(
              onPressed: () async {
                final loggedIn = await Navigator.of(context).push<bool>(
                  MaterialPageRoute(builder: (_) => const LoginScreen()),
                );
                if (loggedIn == true) onLoggedIn();
              },
              child: const Text('Log in'),
            ),
          ],
        ),
      ),
    );
  }
}
