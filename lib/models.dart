import 'package:material_ui/material_ui.dart';

DateTime dateOnly(DateTime value) =>
    DateTime(value.year, value.month, value.day);

DateTime mondayOf(DateTime value) {
  final date = dateOnly(value);
  return date.subtract(Duration(days: date.weekday - DateTime.monday));
}

String minutesLabel(int minutes) {
  final hour = (minutes ~/ 60).toString().padLeft(2, '0');
  final minute = (minutes % 60).toString().padLeft(2, '0');
  return '$hour:$minute';
}

class Course {
  const Course({
    required this.id,
    required this.name,
    required this.teacher,
    required this.location,
    required this.weekday,
    required this.startMinute,
    required this.endMinute,
    required this.startWeek,
    required this.endWeek,
    this.weekInterval = 1,
    this.color = 0xFF2E7D32,
  });

  final String id;
  final String name;
  final String teacher;
  final String location;
  final int weekday;
  final int startMinute;
  final int endMinute;
  final int startWeek;
  final int endWeek;
  final int weekInterval;
  final int color;

  bool occursInWeek(int week) {
    if (week < startWeek || week > endWeek) return false;
    return (week - startWeek) % weekInterval == 0;
  }

  Course copyWith({
    String? name,
    String? teacher,
    String? location,
    int? weekday,
    int? startMinute,
    int? endMinute,
    int? startWeek,
    int? endWeek,
    int? weekInterval,
    int? color,
  }) {
    return Course(
      id: id,
      name: name ?? this.name,
      teacher: teacher ?? this.teacher,
      location: location ?? this.location,
      weekday: weekday ?? this.weekday,
      startMinute: startMinute ?? this.startMinute,
      endMinute: endMinute ?? this.endMinute,
      startWeek: startWeek ?? this.startWeek,
      endWeek: endWeek ?? this.endWeek,
      weekInterval: weekInterval ?? this.weekInterval,
      color: color ?? this.color,
    );
  }

  Map<String, Object> toJson() => {
        'id': id,
        'name': name,
        'teacher': teacher,
        'location': location,
        'weekday': weekday,
        'startMinute': startMinute,
        'endMinute': endMinute,
        'startWeek': startWeek,
        'endWeek': endWeek,
        'weekInterval': weekInterval,
        'color': color,
      };

  static Course? fromJson(Object? value) {
    if (value is! Map) return null;
    int? integer(String key) {
      final raw = value[key];
      if (raw is int) return raw;
      return int.tryParse('$raw');
    }

    final id = '${value['id'] ?? ''}'.trim();
    final name = '${value['name'] ?? ''}'.trim();
    final weekday = integer('weekday');
    final start = integer('startMinute');
    final end = integer('endMinute');
    final startWeek = integer('startWeek');
    final endWeek = integer('endWeek');
    if (id.isEmpty ||
        name.isEmpty ||
        weekday == null ||
        weekday < 1 ||
        weekday > 7 ||
        start == null ||
        end == null ||
        start < 0 ||
        end > 1440 ||
        start >= end ||
        startWeek == null ||
        endWeek == null ||
        startWeek < 1 ||
        startWeek > 40 ||
        endWeek < startWeek ||
        endWeek > 40) {
      return null;
    }
    final interval = integer('weekInterval') ?? 1;
    return Course(
      id: id,
      name: name,
      teacher: '${value['teacher'] ?? ''}'.trim(),
      location: '${value['location'] ?? ''}'.trim(),
      weekday: weekday,
      startMinute: start,
      endMinute: end,
      startWeek: startWeek,
      endWeek: endWeek,
      weekInterval: interval < 1 ? 1 : interval,
      color: integer('color') ?? 0xFF2E7D32,
    );
  }
}

class TaskItem {
  const TaskItem({
    required this.id,
    required this.title,
    this.note = '',
    this.due,
    this.done = false,
  });

  final String id;
  final String title;
  final String note;
  final DateTime? due;
  final bool done;

  TaskItem copyWith({
    String? title,
    String? note,
    DateTime? due,
    bool clearDue = false,
    bool? done,
  }) {
    return TaskItem(
      id: id,
      title: title ?? this.title,
      note: note ?? this.note,
      due: clearDue ? null : due ?? this.due,
      done: done ?? this.done,
    );
  }

  Map<String, Object?> toJson() => {
        'id': id,
        'title': title,
        'note': note,
        'due': due?.toIso8601String(),
        'done': done,
      };

  static TaskItem? fromJson(Object? value) {
    if (value is! Map) return null;
    final id = '${value['id'] ?? ''}'.trim();
    final title = '${value['title'] ?? ''}'.trim();
    if (id.isEmpty || title.isEmpty) return null;
    return TaskItem(
      id: id,
      title: title,
      note: '${value['note'] ?? ''}'.trim(),
      due: DateTime.tryParse('${value['due'] ?? ''}'),
      done: value['done'] == true,
    );
  }
}

class CourseOccurrence {
  const CourseOccurrence({required this.course, required this.start});

  final Course course;
  final DateTime start;
}

const courseColors = <Color>[
  Color(0xFF2E7D32),
  Color(0xFF00796B),
  Color(0xFF1565C0),
  Color(0xFF6A1B9A),
  Color(0xFFC62828),
  Color(0xFFEF6C00),
];
