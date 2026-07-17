// Number, price, and relative-time formatters shared by cards, the detail
// screen, and the sell-form preview so figures read the same everywhere.

const _arabicDigits = ['٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩'];

/// Converts the ASCII digits in [input] to Arabic-Indic digits, and the
/// grouping/decimal separators to their Arabic forms (٬ / ٫). Intended for
/// numeric strings only (counts, grouped numbers) — not free text.
String toArabicDigits(String input) {
  final buffer = StringBuffer();
  for (final rune in input.runes) {
    if (rune >= 0x30 && rune <= 0x39) {
      buffer.write(_arabicDigits[rune - 0x30]);
    } else if (rune == 0x2C) {
      buffer.write('٬'); // ASCII ',' → Arabic thousands separator
    } else if (rune == 0x2E) {
      buffer.write('٫'); // ASCII '.' → Arabic decimal separator
    } else {
      buffer.writeCharCode(rune);
    }
  }
  return buffer.toString();
}

/// Groups an integer with thousands separators, e.g. 25000 → "25,000".
String formatNumber(int value) {
  final negative = value < 0;
  final digits = value.abs().toString();
  final grouped = digits.replaceAllMapped(
    RegExp(r'\B(?=(\d{3})+(?!\d))'),
    (_) => ',',
  );
  return negative ? '-$grouped' : grouped;
}

/// Formats a raw `priceUsd` string ("25000.00", "25000.5", "25000") into a
/// grouped amount without the currency symbol: "25,000" or "25,000.50".
/// Trailing all-zero cents are dropped. Non-numeric input is returned as-is.
String formatPrice(String priceUsd) {
  final value = double.tryParse(priceUsd);
  if (value == null) return priceUsd;
  final whole = value.truncate();
  final grouped = formatNumber(whole);
  final cents = ((value - whole).abs() * 100).round();
  if (cents == 0) return grouped;
  return '$grouped.${cents.toString().padLeft(2, '0')}';
}

class _TimeUnit {
  final int seconds;
  final String one; // 1
  final String two; // 2 (dual)
  final String few; // 3–10
  final String many; // 11+

  const _TimeUnit(this.seconds, this.one, this.two, this.few, this.many);
}

// Largest first. Forms are in the genitive that follows منذ.
const _timeUnits = <_TimeUnit>[
  _TimeUnit(31536000, 'سنة', 'سنتين', 'سنوات', 'سنة'),
  _TimeUnit(2592000, 'شهر', 'شهرين', 'أشهر', 'شهراً'),
  _TimeUnit(86400, 'يوم', 'يومين', 'أيام', 'يوماً'),
  _TimeUnit(3600, 'ساعة', 'ساعتين', 'ساعات', 'ساعة'),
  _TimeUnit(60, 'دقيقة', 'دقيقتين', 'دقائق', 'دقيقة'),
];

/// Arabic count phrase honoring singular/dual/plural rules:
/// 1 → "دقيقة", 2 → "دقيقتين", 3–10 → "٣ دقائق", 11+ → "١١ دقيقة".
String _countPhrase(int n, _TimeUnit u) {
  if (n == 1) return u.one;
  if (n == 2) return u.two;
  final digits = toArabicDigits(n.toString());
  if (n >= 3 && n <= 10) return '$digits ${u.few}';
  return '$digits ${u.many}';
}

/// A relative "time ago" phrase in Arabic, e.g. "منذ ٣ أيام" or "منذ دقيقتين".
/// Anything under a minute (or in the future) reads "الآن".
String arabicTimeAgo(DateTime time, {DateTime? now}) {
  final reference = now ?? DateTime.now();
  final seconds = reference.difference(time).inSeconds;
  if (seconds < 60) return 'الآن';
  for (final unit in _timeUnits) {
    if (seconds >= unit.seconds) {
      final count = seconds ~/ unit.seconds;
      return 'منذ ${_countPhrase(count, unit)}';
    }
  }
  return 'الآن';
}
