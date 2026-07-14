import 'package:flutter/material.dart';

import '../../api/api_client.dart';
import '../../models/dealer.dart';
import '../auth/login_screen.dart';
import '../messages/inbox_screen.dart';
import 'my_listings_screen.dart';

class AccountTab extends StatefulWidget {
  const AccountTab({super.key});

  @override
  State<AccountTab> createState() => _AccountTabState();
}

class _AccountTabState extends State<AccountTab> {
  late Future<(Dealer, int)?> _future;

  @override
  void initState() {
    super.initState();
    _future = _load();
  }

  Future<(Dealer, int)?> _load() async {
    final id = await ApiClient.instance.dealerId;
    if (id == null) return null;
    final dealerJson = await ApiClient.instance.get('/api/dealers/$id');
    final dealer = Dealer.fromJson(dealerJson as Map<String, dynamic>);

    final listingsJson = await ApiClient.instance.get('/api/listings/mine', query: {'size': 100});
    final content = (listingsJson as Map<String, dynamic>)['content'] as List<dynamic>;
    final activeCount = content.where((item) => (item as Map<String, dynamic>)['status'] == 'ACTIVE').length;

    return (dealer, activeCount);
  }

  void _refresh() => setState(() {
        _future = _load();
      });

  Future<void> _logout() async {
    await ApiClient.instance.clearToken();
    _refresh();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Account')),
      body: FutureBuilder<(Dealer, int)?>(
        future: _future,
        builder: (context, snapshot) {
          if (snapshot.connectionState == ConnectionState.waiting) {
            return const Center(child: CircularProgressIndicator());
          }
          final data = snapshot.data;
          if (data == null) {
            return Center(
              child: Padding(
                padding: const EdgeInsets.all(24),
                child: Column(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    Icon(Icons.person_outline, size: 48, color: Theme.of(context).colorScheme.outline),
                    const SizedBox(height: 12),
                    const Text('Log in to manage your account', textAlign: TextAlign.center),
                    const SizedBox(height: 16),
                    FilledButton(
                      onPressed: () async {
                        final loggedIn = await Navigator.of(context).push<bool>(
                          MaterialPageRoute(builder: (_) => const LoginScreen()),
                        );
                        if (loggedIn == true) _refresh();
                      },
                      child: const Text('Log in'),
                    ),
                  ],
                ),
              ),
            );
          }

          final (dealer, activeCount) = data;
          final unlimited = dealer.maxActiveListings < 0;
          final quotaRatio = unlimited ? 0.0 : (activeCount / dealer.maxActiveListings).clamp(0, 1).toDouble();

          return RefreshIndicator(
            onRefresh: () async => _refresh(),
            child: ListView(
              padding: const EdgeInsets.all(16),
              children: [
                Card(
                  child: Padding(
                    padding: const EdgeInsets.all(16),
                    child: Row(
                      children: [
                        CircleAvatar(
                          radius: 28,
                          child: Text(
                            dealer.name.isNotEmpty ? dealer.name[0].toUpperCase() : '?',
                            style: const TextStyle(fontSize: 22),
                          ),
                        ),
                        const SizedBox(width: 16),
                        Expanded(
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Text(dealer.name, style: Theme.of(context).textTheme.titleMedium),
                              Text(dealer.email, style: Theme.of(context).textTheme.bodySmall),
                              Text('${dealer.city} · ${dealer.phone}',
                                  style: Theme.of(context).textTheme.bodySmall),
                            ],
                          ),
                        ),
                        Chip(label: Text(dealer.subscriptionTier)),
                      ],
                    ),
                  ),
                ),
                const SizedBox(height: 12),
                Card(
                  child: Padding(
                    padding: const EdgeInsets.all(16),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text('Active listings', style: Theme.of(context).textTheme.titleSmall),
                        const SizedBox(height: 8),
                        Text(
                          unlimited ? '$activeCount used · unlimited' : '$activeCount / ${dealer.maxActiveListings} used',
                        ),
                        if (!unlimited) ...[
                          const SizedBox(height: 8),
                          ClipRRect(
                            borderRadius: BorderRadius.circular(8),
                            child: LinearProgressIndicator(value: quotaRatio, minHeight: 8),
                          ),
                        ],
                      ],
                    ),
                  ),
                ),
                const SizedBox(height: 12),
                Card(
                  child: Column(
                    children: [
                      ListTile(
                        leading: const Icon(Icons.list_alt),
                        title: const Text('My Listings'),
                        trailing: const Icon(Icons.chevron_right),
                        onTap: () => Navigator.of(context).push(
                          MaterialPageRoute(builder: (_) => const MyListingsScreen()),
                        ).then((_) => _refresh()),
                      ),
                      const Divider(height: 1),
                      ListTile(
                        leading: const Icon(Icons.chat_bubble_outline),
                        title: const Text('Inbox'),
                        trailing: const Icon(Icons.chevron_right),
                        onTap: () => Navigator.of(context).push(
                          MaterialPageRoute(builder: (_) => const InboxScreen()),
                        ),
                      ),
                    ],
                  ),
                ),
                const SizedBox(height: 12),
                OutlinedButton.icon(
                  onPressed: _logout,
                  icon: const Icon(Icons.logout),
                  label: const Text('Log out'),
                ),
              ],
            ),
          );
        },
      ),
    );
  }
}
