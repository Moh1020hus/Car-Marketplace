import 'package:flutter/material.dart';

import '../../api/api_client.dart';
import '../../haptics.dart';
import '../../l10n/api_error_messages.dart';
import '../../widgets/skeleton.dart';

class ChatMessage {
  final int id;
  final bool mine;
  final String body;

  ChatMessage({required this.id, required this.mine, required this.body});

  factory ChatMessage.fromJson(Map<String, dynamic> json) {
    return ChatMessage(
      id: json['id'] as int,
      mine: json['mine'] as bool,
      body: json['body'] as String,
    );
  }
}

class ConversationScreen extends StatefulWidget {
  final int conversationId;
  final String title;

  const ConversationScreen(
      {super.key, required this.conversationId, required this.title});

  @override
  State<ConversationScreen> createState() => _ConversationScreenState();
}

class _ConversationScreenState extends State<ConversationScreen> {
  final _messageController = TextEditingController();
  late Future<List<ChatMessage>> _future;
  bool _sending = false;
  bool _hasMore = false;
  bool _loadingMore = false;
  int _nextPage = 0;

  @override
  void initState() {
    super.initState();
    _future = _load();
  }

  @override
  void dispose() {
    _messageController.dispose();
    super.dispose();
  }

  Future<List<ChatMessage>> _load() async {
    final page = await ApiClient.instance.getPage<ChatMessage>(
      '/api/conversations/${widget.conversationId}/messages',
      query: {'page': 0, 'size': 50},
      decodeItem: (item) => ChatMessage.fromJson(item as Map<String, dynamic>),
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
      final page = await ApiClient.instance.getPage<ChatMessage>(
        '/api/conversations/${widget.conversationId}/messages',
        query: {'page': _nextPage, 'size': 50},
        decodeItem: (item) =>
            ChatMessage.fromJson(item as Map<String, dynamic>),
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

  Future<void> _send() async {
    final text = _messageController.text.trim();
    if (text.isEmpty) return;
    setState(() => _sending = true);
    try {
      await AppHaptics.light();
      await ApiClient.instance.post(
        '/api/conversations/${widget.conversationId}/messages',
        body: {'message': text},
      );
      _messageController.clear();
      setState(() {
        _future = _load();
      });
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text(localizedApiErrorWithReference(e))),
        );
      }
    } finally {
      if (mounted) setState(() => _sending = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: Text(widget.title)),
      body: Column(
        children: [
          Expanded(
            child: FutureBuilder<List<ChatMessage>>(
              future: _future,
              builder: (context, snapshot) {
                if (snapshot.connectionState == ConnectionState.waiting) {
                  return Shimmer(
                    child: ListView(
                      physics: const NeverScrollableScrollPhysics(),
                      padding: const EdgeInsets.all(12),
                      children: const [
                        SkeletonMessageBubble(widthFactor: 0.55),
                        SkeletonMessageBubble(mine: true, widthFactor: 0.4),
                        SkeletonMessageBubble(widthFactor: 0.65),
                        SkeletonMessageBubble(widthFactor: 0.35),
                        SkeletonMessageBubble(mine: true, widthFactor: 0.5),
                        SkeletonMessageBubble(mine: true, widthFactor: 0.3),
                      ],
                    ),
                  );
                }
                if (snapshot.hasError) {
                  return Center(
                    child: Padding(
                      padding: const EdgeInsets.all(24),
                      child: Column(
                        mainAxisSize: MainAxisSize.min,
                        children: [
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
                            onPressed: () => setState(() {
                              _future = _load();
                            }),
                            icon: const Icon(Icons.refresh_rounded),
                            label: const Text('إعادة المحاولة'),
                          ),
                        ],
                      ),
                    ),
                  );
                }
                final messages = snapshot.data ?? [];
                if (messages.isEmpty) {
                  return const Center(child: Text('ابدأ المحادثة!'));
                }
                return ListView.builder(
                  padding: const EdgeInsets.all(12),
                  itemCount: messages.length + (_hasMore ? 1 : 0),
                  itemBuilder: (context, index) {
                    if (index == messages.length) {
                      return Padding(
                        padding: const EdgeInsets.symmetric(vertical: 8),
                        child: Column(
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
                              label: const Text('عرض رسائل أحدث'),
                            ),
                            if (_loadingMore) ...const [
                              SizedBox(height: 8),
                              Shimmer(
                                child: SkeletonMessageBubble(widthFactor: 0.5),
                              ),
                            ],
                          ],
                        ),
                      );
                    }
                    final m = messages[index];
                    return Align(
                      alignment:
                          m.mine ? Alignment.centerRight : Alignment.centerLeft,
                      child: Container(
                        margin: const EdgeInsets.symmetric(vertical: 4),
                        padding: const EdgeInsets.symmetric(
                            horizontal: 14, vertical: 10),
                        constraints: BoxConstraints(
                            maxWidth: MediaQuery.of(context).size.width * 0.75),
                        decoration: BoxDecoration(
                          color: m.mine
                              ? Theme.of(context).colorScheme.primary
                              : Theme.of(context)
                                  .colorScheme
                                  .surfaceContainerHighest,
                          borderRadius: BorderRadius.circular(14),
                        ),
                        child: Text(
                          m.body,
                          style: TextStyle(
                            color: m.mine
                                ? Theme.of(context).colorScheme.onPrimary
                                : null,
                          ),
                        ),
                      ),
                    );
                  },
                );
              },
            ),
          ),
          SafeArea(
            child: Padding(
              padding: const EdgeInsets.all(8),
              child: Row(
                children: [
                  Expanded(
                    child: TextField(
                      controller: _messageController,
                      decoration:
                          const InputDecoration(hintText: 'اكتب رسالة...'),
                      onSubmitted: (_) => _send(),
                    ),
                  ),
                  const SizedBox(width: 8),
                  IconButton.filled(
                    onPressed: _sending ? null : _send,
                    icon: const Icon(Icons.send),
                  ),
                ],
              ),
            ),
          ),
        ],
      ),
    );
  }
}
