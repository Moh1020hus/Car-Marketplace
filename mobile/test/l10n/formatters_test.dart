import 'package:flutter_test/flutter_test.dart';
import 'package:souq_sayarat/l10n/formatters.dart';

void main() {
  group('formatNumber', () {
    test('groups thousands', () {
      expect(formatNumber(0), '0');
      expect(formatNumber(999), '999');
      expect(formatNumber(1000), '1,000');
      expect(formatNumber(25000), '25,000');
      expect(formatNumber(1234567), '1,234,567');
      expect(formatNumber(-25000), '-25,000');
    });
  });

  group('formatPrice', () {
    test('drops all-zero cents and groups thousands', () {
      expect(formatPrice('25000.00'), '25,000');
      expect(formatPrice('25000'), '25,000');
      expect(formatPrice('999.00'), '999');
    });

    test('keeps non-zero cents padded to two digits', () {
      expect(formatPrice('25000.5'), '25,000.50');
      expect(formatPrice('1999.99'), '1,999.99');
    });

    test('returns non-numeric input unchanged', () {
      expect(formatPrice('POA'), 'POA');
    });
  });

  group('toArabicDigits', () {
    test('maps ASCII digits and leaves the rest', () {
      expect(toArabicDigits('124'), '١٢٤');
      expect(toArabicDigits('3 أيام'), '٣ أيام');
    });

    test('maps grouping and decimal separators to Arabic forms', () {
      expect(toArabicDigits('15,000'), '١٥٬٠٠٠');
      expect(toArabicDigits('1,234.50'), '١٬٢٣٤٫٥٠');
    });
  });

  group('arabicTimeAgo plural boundaries', () {
    final now = DateTime(2026, 7, 17, 12, 0, 0);
    DateTime ago(Duration d) => now.subtract(d);

    test('under a minute reads الآن', () {
      expect(arabicTimeAgo(ago(const Duration(seconds: 5)), now: now), 'الآن');
      // Future timestamps clamp to الآن too.
      expect(
        arabicTimeAgo(now.add(const Duration(minutes: 5)), now: now),
        'الآن',
      );
    });

    test('singular (1) uses the bare noun, no digit', () {
      expect(arabicTimeAgo(ago(const Duration(minutes: 1)), now: now),
          'منذ دقيقة');
      expect(arabicTimeAgo(ago(const Duration(hours: 1)), now: now),
          'منذ ساعة');
      expect(arabicTimeAgo(ago(const Duration(days: 1)), now: now), 'منذ يوم');
    });

    test('dual (2) uses the dual form, no digit', () {
      expect(arabicTimeAgo(ago(const Duration(minutes: 2)), now: now),
          'منذ دقيقتين');
      expect(arabicTimeAgo(ago(const Duration(days: 2)), now: now),
          'منذ يومين');
    });

    test('3–10 uses the plural (jam) form with an Arabic digit', () {
      expect(arabicTimeAgo(ago(const Duration(days: 3)), now: now),
          'منذ ٣ أيام');
      expect(arabicTimeAgo(ago(const Duration(hours: 10)), now: now),
          'منذ ١٠ ساعات');
    });

    test('11+ uses the singular-accusative form with an Arabic digit', () {
      expect(arabicTimeAgo(ago(const Duration(days: 11)), now: now),
          'منذ ١١ يوماً');
      expect(arabicTimeAgo(ago(const Duration(minutes: 30)), now: now),
          'منذ ٣٠ دقيقة');
    });

    test('rolls up to larger units', () {
      expect(arabicTimeAgo(ago(const Duration(days: 60)), now: now),
          'منذ شهرين');
      expect(arabicTimeAgo(ago(const Duration(days: 400)), now: now),
          'منذ سنة');
    });
  });
}
