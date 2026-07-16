import 'package:flutter/material.dart';

import '../../api/api_client.dart';
import '../../l10n/api_error_messages.dart';
import '../../widgets/skeleton.dart';
import 'conversation_screen.dart';

class ConversationSummary {
  final int id;
  final String listingMake;
  final String listingModel;
  final String otherPartyName;
  final String? lastMessagePreview;
  final int unreadCount;

  ConversationSummary({
    required this.id,
    required this.listingMake,
    required this.listingModel,
    required this.otherPartyName,
    required this.lastMessagePreview,
    required this.unreadCount,
  });

  factory ConversationSummary.fromJson(Map<String, dynamic> json) {
    return ConversationSummary(
      id: json['id'] as int,
      listingMake: json['listingMake'] as String,
      listingModel: json['listingModel'] as String,
      otherPartyName: json['otherPartyName'] as String,
      lastMessagePreview: json['lastMessagePreview'] as String?,
      unreadCount: json['unreadCount'] as int,
    );
  }
}

class InboxScreen extends StatefulWidget {
  const InboxScreen({super.key});

  @override
  State<InboxScreen> createState() => _InboxScreenState();
}

class _InboxScreenState extends State<InboxScreen> {
  late Future<List<ConversationSummary>> _future;
  bool _hasMore = false;
  bool _loadingMore = false;
  int _nextPage = 0;

  @override
  void initState() {
    super.initState();
    _future = _load();
  }

  Future<List<ConversationSummary>> _load() async {
    final page = await ApiClient.instance.getPage<ConversationSummary>(
      '/api/conversations',
      query: {'page': 0, 'size': 20},
      decodeItem: (item) =>
          ConversationSummary.fromJson(item as Map<String, dynamic>),
    );
    _hasMore = page.hasNext;
    _nextPage = page.number + 1;
    return page.content;
  }

  Future<void> _loadMore() async {
    if (_loadingMore || !_hasMore) return;
    setState(() => _loadingMore = true);
    try {
      final current = await _future;
      final page = await ApiClient.instance.getPage<ConversationSummary>(
        '/api/conversations',
        query: {'page': _nextPage, 'size': 20},
        decodeItem: (item) =>
            ConversationSummary.fromJson(item as Map<String, dynamic>),
      );
      if (!mounted) return;
      setState(() {
        _hasMore = page.hasNext;
        _nextPage = page.number + 1;
        _future = Future.value([...current, ...page.content]);
      });
    } catch (error) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text(localizedApiErrorWithReference(error))),
        );
      }
    } finally {
      if (mounted) setState(() => _loadingMore = false);
    }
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
      appBar: AppBar(title: const Text('الرسائل')),
      body: RefreshIndicator(
        onRefresh: _refresh,
        child: FutureBuilder<List<ConversationSummary>>(
          future: _future,
          builder: (context, snapshot) {
            if (snapshot.connectionState == ConnectionState.waiting) {
              return Shimmer(
                child: ListView.separated(
                  physics: const NeverScrollableScrollPhysics(),
                  itemCount: 8,
                  separatorBuilder: (_, __) => const Divider(height: 1),
                  itemBuilder: (_, __) => const SkeletonConversationTile(),
                ),
              );
            }
            if (snapshot.hasError) {
              return ListView(
                padding: const EdgeInsets.all(24),
                children: [
                  const SizedBox(height: 64),
                  Text(
                    [
                      localizedApiError(snapshot.error!),
                      if (apiErrorReference(snapshot.error!) != null)
                        apiErrorReference(snapshot.error!)!,
                    ].join('\n'),
                    textAlign: TextAlign.center,
                  ),
                  const SizedBox(height: 12),
                  FilledButton.icon(
                    onPressed: _refresh,
                    icon: const Icon(Icons.refresh_rounded),
                    label: const Text('إعادة المحاولة'),
                  ),
                ],
              );
            }
            final conversations = snapshot.data ?? [];
            if (conversations.isEmpty) {
              return ListView(
                children: const [
                  SizedBox(height: 80),
                  Center(child: Text('لا توجد محادثات بعد')),
                ],
              );
            }
            return ListView.separated(
              itemCount: conversations.length + (_hasMore ? 1 : 0),
              separatorBuilder: (_, __) => const Divider(height: 1),
              itemBuilder: (context, index) {
                if (index == conversations.length) {
                  return Padding(
                    padding: const EdgeInsets.all(12),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.stretch,
                      children: [
                        OutlinedButton.icon(
                          onPressed: _loadingMore ? null : _loadMore,
                          icon: _loadingMore
                              ? const SizedBox(
                                  width: 16,
                                  height: 16,
                                  child: CircularProgressIndicator(
                                    strokeWidth: 2,
                                  ),
                                )
                              : const Icon(Icons.expand_more_rounded),
                          label: const Text('عرض المزيد'),
                        ),
                        if (_loadingMore)
                          const Shimmer(child: SkeletonConversationTile()),
                      ],
                    ),
                  );
                }
                final c = conversations[index];
                return ListTile(
                  leading: CircleAvatar(
                    child: Text(c.otherPartyName.isNotEmpty
                        ? c.otherPartyName[0].toUpperCase()
                        : '?'),
                  ),
                  title: Text(c.otherPartyName),
                  subtitle: Text(
                    '${c.listingMake} ${c.listingModel} • ${c.lastMessagePreview ?? ''}',
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                  ),
                  trailing: c.unreadCount > 0
                      ? CircleAvatar(
                          radius: 11,
                          backgroundColor:
                              Theme.of(context).colorScheme.secondary,
                          child: Text(
                            '${c.unreadCount}',
                            style: const TextStyle(
                                fontSize: 11, color: Colors.black),
                          ),
                        )
                      : null,
                  onTap: () async {
                    await Navigator.of(context).push(
                      MaterialPageRoute(
                        builder: (_) => ConversationScreen(
                          conversationId: c.id,
                          title: c.otherPartyName,
                        ),
                      ),
                    );
                    _refresh();
                  },
                );
              },
            );
          },
        ),
      ),
    );
  }
}
