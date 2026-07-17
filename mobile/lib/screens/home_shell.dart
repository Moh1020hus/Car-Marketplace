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
  const HomeShell({
    super.key,
    required this.themeMode,
    required this.onToggleTheme,
  });

  final ThemeMode themeMode;
  final VoidCallback onToggleTheme;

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
        onOpenSell: () => setState(() => _index = 2),
        isDark: widget.themeMode == ThemeMode.dark,
        onToggleTheme: widget.onToggleTheme,
      ),
      SearchScreen(key: ValueKey('search-$_authRevision')),
      SellTab(key: ValueKey('sell-$_authRevision')),
      SavedTab(
        key: ValueKey('saved-$_authRevision-$_savedRevision'),
        onBrowse: () => setState(() => _index = 0),
      ),
      AccountTab(key: ValueKey('account-$_authRevision')),
    ];

    return LiquidBackground(
      child: Scaffold(
        backgroundColor: Colors.transparent,
        extendBody: true,
        // Cross-fade between tabs (150 ms) while keeping every tab's state
        // alive — like IndexedStack, but the switch dissolves instead of
        // snapping. Hidden tabs are pointer-inert and their tickers paused.
        body: Stack(
          children: [
            for (var i = 0; i < tabs.length; i++)
              AnimatedOpacity(
                duration: const Duration(milliseconds: 150),
                curve: Curves.easeOut,
                opacity: _index == i ? 1 : 0,
                child: IgnorePointer(
                  ignoring: _index != i,
                  child: TickerMode(
                    enabled: _index == i,
                    child: tabs[i],
                  ),
                ),
              ),
          ],
        ),
        bottomNavigationBar: LiquidGlass(
          padding: EdgeInsets.zero,
          borderRadius: BorderRadius.zero,
          blur: 22,
          opacity: 0.90,
          child: SafeArea(
            top: false,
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
                  selectedIcon: _SelectedNavigationIcon(Icons.home_rounded),
                  label: 'الرئيسية',
                ),
                NavigationDestination(
                  icon: Icon(Icons.search_rounded),
                  selectedIcon: _SelectedNavigationIcon(Icons.search_rounded),
                  label: 'البحث',
                ),
                NavigationDestination(
                  icon: Icon(Icons.add_circle_rounded),
                  selectedIcon:
                      _SelectedNavigationIcon(Icons.add_circle_rounded),
                  label: 'بيع',
                ),
                NavigationDestination(
                  icon: Icon(Icons.favorite_rounded),
                  selectedIcon: _SelectedNavigationIcon(Icons.favorite_rounded),
                  label: 'المفضلة',
                ),
                NavigationDestination(
                  icon: Icon(Icons.person_rounded),
                  selectedIcon: _SelectedNavigationIcon(Icons.person_rounded),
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

class _SelectedNavigationIcon extends StatelessWidget {
  final IconData icon;

  const _SelectedNavigationIcon(this.icon);

  @override
  Widget build(BuildContext context) {
    return SizedBox(
      height: 29,
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          Icon(icon, size: 23),
          const SizedBox(height: 4),
          Container(
            width: 14,
            height: 1,
            color: Theme.of(context).colorScheme.onSurface,
          ),
        ],
      ),
    );
  }
}
