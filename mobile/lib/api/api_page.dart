class ApiPage<T> {
  final List<T> content;
  final int number;
  final int size;
  final int totalElements;
  final int totalPages;
  final bool first;
  final bool last;
  final bool empty;

  const ApiPage({
    required this.content,
    required this.number,
    required this.size,
    required this.totalElements,
    required this.totalPages,
    required this.first,
    required this.last,
    required this.empty,
  });

  factory ApiPage.fromJson(
    Map<String, dynamic> json,
    T Function(Object? json) decodeItem,
  ) {
    final rawContent = json['content'];
    if (rawContent is! List) {
      throw const FormatException('Page response is missing content');
    }
    return ApiPage(
      content: rawContent.map(decodeItem).toList(growable: false),
      number: (json['number'] as num?)?.toInt() ?? 0,
      size: (json['size'] as num?)?.toInt() ?? rawContent.length,
      totalElements:
          (json['totalElements'] as num?)?.toInt() ?? rawContent.length,
      totalPages: (json['totalPages'] as num?)?.toInt() ?? 1,
      first: json['first'] as bool? ?? true,
      last: json['last'] as bool? ?? true,
      empty: json['empty'] as bool? ?? rawContent.isEmpty,
    );
  }

  bool get hasNext => !last && number + 1 < totalPages;
}
