import 'dart:async';

import 'package:http/http.dart' as http;

import '../api/api_exception.dart';

const Map<String, String> _fieldLabels = {
  'name': 'الاسم',
  'email': 'البريد الإلكتروني',
  'password': 'كلمة المرور',
  'phone': 'رقم الهاتف',
  'city': 'المدينة',
  'make': 'الماركة',
  'model': 'الطراز',
  'year': 'سنة الصنع',
  'priceUsd': 'السعر',
  'mileageKm': 'المسافة المقطوعة',
  'message': 'الرسالة',
};

String localizedApiError(Object error) {
  if (error is TimeoutException) {
    return 'انتهت مهلة الاتصال. تحقق من الشبكة وحاول مجدداً.';
  }
  if (error is http.ClientException) {
    return 'تعذر الاتصال بالخادم. تحقق من تشغيله ومن اتصال الشبكة.';
  }
  if (error is! ApiException) {
    return 'حدث خطأ غير متوقع. حاول مجدداً.';
  }

  if (error.fieldErrors.isNotEmpty) {
    final field = error.fieldErrors.keys.first.split('.').last;
    final label = _fieldLabels[field] ?? field;
    return 'تحقق من حقل $label ثم حاول مجدداً.';
  }

  return switch (error.code) {
    'RATE_LIMITED' => error.retryAfter == null
        ? 'تم إرسال طلبات كثيرة. انتظر قليلاً ثم حاول مجدداً.'
        : 'تم إرسال طلبات كثيرة. حاول مجدداً بعد ${error.retryAfter!.inSeconds} ثانية.',
    'UNAUTHORIZED' => 'انتهت جلسة تسجيل الدخول. سجّل الدخول مجدداً.',
    'FORBIDDEN' => 'ليس لديك صلاحية لتنفيذ هذا الإجراء.',
    'NOT_FOUND' => 'تعذر العثور على العنصر المطلوب.',
    'CONFLICT' => 'يتعارض الطلب مع بيانات موجودة مسبقاً.',
    'PAYMENT_REQUIRED' => 'تحتاج إلى ترقية الاشتراك لإتمام هذا الإجراء.',
    'PAYLOAD_TOO_LARGE' => 'حجم الصورة كبير جداً. اختر صورة أصغر.',
    'SERVICE_UNAVAILABLE' => 'الخدمة غير متاحة حالياً. حاول مجدداً لاحقاً.',
    'VALIDATION_FAILED' ||
    'INVALID_PARAMETER' ||
    'MISSING_PARAMETER' ||
    'MISSING_REQUEST_PART' ||
    'MALFORMED_REQUEST' ||
    'BAD_REQUEST' =>
      'بعض البيانات غير صحيحة. راجع المدخلات وحاول مجدداً.',
    _ when error.statusCode == 401 =>
      'انتهت جلسة تسجيل الدخول. سجّل الدخول مجدداً.',
    _ when error.statusCode == 429 =>
      'تم إرسال طلبات كثيرة. انتظر قليلاً ثم حاول مجدداً.',
    _ => 'تعذر إكمال الطلب. حاول مجدداً.',
  };
}

String? apiErrorReference(Object error) {
  if (error is! ApiException || error.requestId == null) return null;
  return 'رقم الطلب: ${error.requestId}';
}

String localizedApiErrorWithReference(Object error) {
  final reference = apiErrorReference(error);
  return [
    localizedApiError(error),
    if (reference != null) reference,
  ].join('\n');
}
