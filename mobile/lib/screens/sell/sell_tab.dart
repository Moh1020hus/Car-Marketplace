import 'package:flutter/material.dart';

import '../../api/api_client.dart';
import '../account/my_listings_screen.dart';
import '../auth/login_screen.dart';
import '../listing/add_edit_listing_screen.dart';

class SellTab extends StatefulWidget {
  const SellTab({super.key});

  @override
  State<SellTab> createState() => _SellTabState();
}

class _SellTabState extends State<SellTab> {
  late Future<bool> _loggedInFuture;

  @override
  void initState() {
    super.initState();
    _loggedInFuture = ApiClient.instance.isLoggedIn;
  }

  void _refresh() => setState(() {
        _loggedInFuture = ApiClient.instance.isLoggedIn;
      });

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Sell')),
      body: FutureBuilder<bool>(
        future: _loggedInFuture,
        builder: (context, snapshot) {
          if (!snapshot.hasData) return const Center(child: CircularProgressIndicator());
          if (snapshot.data == false) {
            return Center(
              child: Padding(
                padding: const EdgeInsets.all(24),
                child: Column(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    Icon(Icons.sell_outlined, size: 48, color: Theme.of(context).colorScheme.outline),
                    const SizedBox(height: 12),
                    const Text('Log in to post a listing', textAlign: TextAlign.center),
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
          return Center(
            child: Padding(
              padding: const EdgeInsets.all(24),
              child: Column(
                mainAxisSize: MainAxisSize.min,
                children: [
                  Icon(Icons.directions_car_filled, size: 56, color: Theme.of(context).colorScheme.primary),
                  const SizedBox(height: 16),
                  Text('Ready to sell your car?', style: Theme.of(context).textTheme.titleMedium),
                  const SizedBox(height: 20),
                  FilledButton.icon(
                    onPressed: () => Navigator.of(context).push(
                      MaterialPageRoute(builder: (_) => const AddEditListingScreen()),
                    ),
                    icon: const Icon(Icons.add),
                    label: const Text('Post a new listing'),
                  ),
                  const SizedBox(height: 12),
                  OutlinedButton.icon(
                    onPressed: () => Navigator.of(context).push(
                      MaterialPageRoute(builder: (_) => const MyListingsScreen()),
                    ),
                    icon: const Icon(Icons.list_alt),
                    label: const Text('Manage my listings'),
                  ),
                ],
              ),
            ),
          );
        },
      ),
    );
  }
}
