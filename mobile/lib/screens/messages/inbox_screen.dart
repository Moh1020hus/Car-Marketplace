import 'package:flutter/material.dart';

import '../../api/api_client.dart';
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

  @override
  void initState() {
    super.initState();
    _future = _load();
  }

  Future<List<ConversationSummary>> _load() async {
    final body = await ApiClient.instance.get('/api/conversations');
    final content = (body as Map<String, dynamic>)['content'] as List<dynamic>;
    return content.map((item) => ConversationSummary.fromJson(item as Map<String, dynamic>)).toList();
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
      appBar: AppBar(title: const Text('Inbox')),
      body: RefreshIndicator(
        onRefresh: _refresh,
        child: FutureBuilder<List<ConversationSummary>>(
          future: _future,
          builder: (context, snapshot) {
            if (snapshot.connectionState == ConnectionState.waiting) {
              return const Center(child: CircularProgressIndicator());
            }
            final conversations = snapshot.data ?? [];
            if (conversations.isEmpty) {
              return ListView(
                children: const [
                  SizedBox(height: 80),
                  Center(child: Text('No conversations yet.')),
                ],
              );
            }
            return ListView.separated(
              itemCount: conversations.length,
              separatorBuilder: (_, __) => const Divider(height: 1),
              itemBuilder: (context, index) {
                final c = conversations[index];
                return ListTile(
                  leading: CircleAvatar(
                    child: Text(c.otherPartyName.isNotEmpty ? c.otherPartyName[0].toUpperCase() : '?'),
                  ),
                  title: Text(c.otherPartyName),
                  subtitle: Text(
                    '${c.listingMake} ${c.listingModel} · ${c.lastMessagePreview ?? ''}',
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                  ),
                  trailing: c.unreadCount > 0
                      ? CircleAvatar(
                          radius: 11,
                          backgroundColor: Theme.of(context).colorScheme.secondary,
                          child: Text(
                            '${c.unreadCount}',
                            style: const TextStyle(fontSize: 11, color: Colors.black),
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
