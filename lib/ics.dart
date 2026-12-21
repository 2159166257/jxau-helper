import 'models.dart';

class IcsImportResult {
  const IcsImportResult({required this.courses, required this.skipped});

  final List<Course> courses;
  final int skipped;
}

IcsImportResult parseIcsCourses(String source, DateTime semesterStart) {
  final lines = <String>[];
  for (final raw
      in source.replaceAll('\r\n', '\n').replaceAll('\r', '\n').split('\n')) {
    if (raw.isEmpty) continue;
    if ((raw.startsWith(' ') || raw.startsWith('\t')) && lines.isNotEmpty) {
      lines[lines.length - 1] += raw.substring(1);
    } else {
      lines.add(raw);
    }
  }

  final events = <Map<String, String>>[];
  Map<String, String>? current;
  for (final line in lines) {
    if (line == 'BEGIN:VEVENT') {
      current = {};
      continue;
    }
    if (line == 'END:VEVENT') {
      if (current != null) events.add(current);
      current = null;
      continue;
    }
    final separator = line.indexOf(':');
    if (current == null || separator < 1) continue;
    final left = line.substring(0, separator);
    final name = left.split(';').first.toUpperCase();
    current[name] = line.substring(separator + 1);
  }

  final courses = <Course>[];
  var skipped = 0;
  final batch = DateTime.now().microsecondsSinceEpoch;
  for (final event in events) {
    final name = _unescape(event['SUMMARY'] ?? '').trim();
    final start = _parseIcsDate(event['DTSTART']);
    final end = _parseIcsDate(event['DTEND']);
    if (name.isEmpty ||
        start == null ||
        end == null ||
        start.year != end.year ||
        start.month != end.month ||
        start.day != end.day ||
        !end.isAfter(start)) {
      skipped++;
      continue;
    }

    final startWeek =
        mondayOf(start).difference(mondayOf(semesterStart)).inDays ~/ 7 + 1;
    if (startWeek < 1 || startWeek > 40) {
      skipped++;
      continue;
    }
    var endWeek = startWeek;
    var interval = 1;
    final rule = _parseRule(event['RRULE']);
    if (rule.isNotEmpty && rule['FREQ'] != 'WEEKLY') {
      skipped++;
      continue;
    }
    interval = int.tryParse(rule['INTERVAL'] ?? '') ?? 1;
    if (interval < 1) interval = 1;
    final count = int.tryParse(rule['COUNT'] ?? '');
    if (count != null && count > 1) {
      endWeek = startWeek + (count - 1) * interval;
    }
    final until = _parseIcsDate(rule['UNTIL'], allowDateOnly: true);
    if (until != null) {
      final untilWeek =
          mondayOf(until).difference(mondayOf(semesterStart)).inDays ~/ 7 + 1;
      if (untilWeek > endWeek) endWeek = untilWeek;
    }
    if (endWeek > 40) endWeek = 40;

    final uid = event['UID']?.trim();
    courses.add(Course(
      id: uid == null || uid.isEmpty
          ? 'ics-$batch-${courses.length}'
          : 'ics-${uid.hashCode}-${start.millisecondsSinceEpoch}',
      name: name,
      teacher: '',
      location: _unescape(event['LOCATION'] ?? '').trim(),
      weekday: start.weekday,
      startMinute: start.hour * 60 + start.minute,
      endMinute: end.hour * 60 + end.minute,
      startWeek: startWeek,
      endWeek: endWeek,
      weekInterval: interval,
    ));
  }
  return IcsImportResult(courses: courses, skipped: skipped);
}

Map<String, String> _parseRule(String? source) {
  if (source == null) return {};
  final result = <String, String>{};
  for (final part in source.split(';')) {
    final separator = part.indexOf('=');
    if (separator < 1) continue;
    result[part.substring(0, separator).toUpperCase()] =
        part.substring(separator + 1);
  }
  return result;
}

String _unescape(String value) {
  return value
      .replaceAll(r'\n', '\n')
      .replaceAll(r'\N', '\n')
      .replaceAll(r'\,', ',')
      .replaceAll(r'\;', ';')
      .replaceAll(r'\\', r'\');
}

DateTime? _parseIcsDate(String? raw, {bool allowDateOnly = false}) {
  if (raw == null) return null;
  final match =
      RegExp(r'^(\d{4})(\d{2})(\d{2})(?:T(\d{2})(\d{2})(\d{2})?(Z)?)?$')
          .firstMatch(raw.trim());
  if (match == null) return null;
  if (match.group(4) == null && !allowDateOnly) return null;
  final year = int.parse(match.group(1)!);
  final month = int.parse(match.group(2)!);
  final day = int.parse(match.group(3)!);
  final hour = int.tryParse(match.group(4) ?? '') ?? 0;
  final minute = int.tryParse(match.group(5) ?? '') ?? 0;
  final second = int.tryParse(match.group(6) ?? '') ?? 0;
  final utc = match.group(7) == 'Z';
  final value = utc
      ? DateTime.utc(year, month, day, hour, minute, second)
      : DateTime(year, month, day, hour, minute, second);
  if (value.year != year || value.month != month || value.day != day) {
    return null;
  }
  return utc ? value.toLocal() : value;
}
