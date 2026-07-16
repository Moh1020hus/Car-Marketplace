import 'dart:async';

import 'package:flutter/material.dart';

import '../api/api_client.dart';
import '../widgets/liquid_glass.dart';
import 'account/account_tab.dart';
import 'home/home_tab.dart';
import 'saved/saved_tab.dart';
import 'search/search_screen.dart';
import 'sell/sell_tab.dart';

class HomeShell extends StatefulWidget {
  const HomeShell({super.key});

  @override
  State<HomeShell> createState() => _HomeShellState();
}

class _HomeShellState extends State<HomeShell> {
  int _index = 0;
  int _authRevision = 0;
  int _homeRevision = 0;
  int _savedRevision = 0;
  late final StreamSubscription<bool> _authStateSubscription;

  @override
  void initState() {
    super.initState();
    _authStateSubscription = ApiClient.instance.authStateChanges.listen((_) {
      if (mounted) {
        setState(() => _authRevision++);
      }
    });
  }

  @override
  void dispose() {
    _authStateSubscription.cancel();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final tabs = [
      HomeTab(
        key: ValueKey('home-$_authRevision-$_homeRevision'),
        onOpenSearch: () => setState(() => _index = 1),
      ),
      SearchScreen(key: ValueKey('search-$_authRevision')),
      SellTab(key: ValueKey('sell-$_authRevision')),
      SavedTab(key: ValueKey('saved-$_authRevision-$_savedRevision')),
      AccountTab(key: ValueKey('account-$_authRevision')),
    ];

    return LiquidBackground(
      child: Scaffold(
        backgroundColor: Colors.transparent,
        extendBody: true,
        body: IndexedStack(index: _index, children: tabs),
        bottomNavigationBar: SafeArea(
          minimum: const EdgeInsets.fromLTRB(12, 0, 12, 10),
          child: LiquidGlass(
            padding: EdgeInsets.zero,
            borderRadius: BorderRadius.circular(30),
            blur: 28,
            opacity:
                Theme.of(context).brightness == Brightness.dark ? 0.13 : 0.72,
            child: NavigationBar(
              selectedIndex: _index,
              onDestinationSelected: (i) {
                setState(() {
                  if (i == 0 && _index != 0) _homeRevision++;
                  if (i == 3 && _index != 3) _savedRevision++;
                  _index = i;
                });
              },
              destinations: const [
                NavigationDestination(
                  icon: Icon(Icons.home_rounded),
                  label: 'الرئيسية',
                ),
                NavigationDestination(
                  icon: Icon(Icons.search_rounded),
                  label: 'البحث',
                ),
                NavigationDestination(
                  icon: Icon(Icons.add_circle_rounded),
                  label: 'بيع',
                ),
                NavigationDestination(
                  icon: Icon(Icons.favorite_rounded),
                  label: 'المفضلة',
                ),
                NavigationDestination(
                  icon: Icon(Icons.person_rounded),
                  label: 'الحساب',
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}
