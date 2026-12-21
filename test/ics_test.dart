import 'package:flutter_test/flutter_test.dart';
import 'package:qingmiao_campus/ics.dart';

void main() {
  test('导入每周课程、重复次数与折叠文本', () {
    const source = '''BEGIN:VCALENDAR
BEGIN:VEVENT
UID:course-english@example.test
SUMMARY:大学英语\\, 读写
DTSTART:20260907T080000
DTEND:20260907T093500
RRULE:FREQ=WEEKLY;INTERVAL=2;COUNT=3
LOCATION:教学楼 A203
DESCRIPTION:第一行
 第二行
END:VEVENT
END:VCALENDAR''';
    final result = parseIcsCourses(source, DateTime(2026, 9, 7));
    expect(result.skipped, 0);
    expect(result.courses, hasLength(1));
    final course = result.courses.single;
    expect(course.name, '大学英语, 读写');
    expect(course.location, '教学楼 A203');
    expect(course.startWeek, 1);
    expect(course.endWeek, 5);
    expect(course.weekInterval, 2);
    expect(course.occursInWeek(1), isTrue);
    expect(course.occursInWeek(2), isFalse);
    expect(course.occursInWeek(5), isTrue);
  });

  test('跳过一次性的全天事件', () {
    const source = '''BEGIN:VCALENDAR
BEGIN:VEVENT
SUMMARY:开学典礼
DTSTART:20260907
DTEND:20260908
END:VEVENT
END:VCALENDAR''';
    final result = parseIcsCourses(source, DateTime(2026, 9, 7));
    expect(result.courses, isEmpty);
    expect(result.skipped, 1);
  });
}
