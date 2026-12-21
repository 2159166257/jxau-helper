import 'dart:async';
import 'dart:convert';
import 'dart:math';

import 'package:material_ui/material_ui.dart';
import 'package:shared_preferences/shared_preferences.dart';

import 'models.dart';

class CampusStore extends ChangeNotifier {
  CampusStore(this._preferences);

  static const _stateKey = 'qingmiao_state_v1';
  final SharedPreferences _preferences;
  final _random = Random.secure();

  bool setupDone = false;
  DateTime semesterStart = mondayOf(DateTime.now());
  List<Course> courses = [];
  List<TaskItem> tasks = [];
  ThemeMode themeMode = ThemeMode.system;

  int get currentWeek => weekForDate(DateTime.now());

  int weekForDate(DateTime date) {
    return mondayOf(date).difference(mondayOf(semesterStart)).inDays ~/ 7 + 1;
  }

  DateTime dateFor(int week, int weekday) {
    return mondayOf(semesterStart).add(
      Duration(days: (week - 1) * 7 + weekday - 1),
    );
  }

  List<Course> coursesForWeek(int week) {
    final result =
        courses.where((course) => course.occursInWeek(week)).toList();
    result.sort((a, b) {
      final day = a.weekday.compareTo(b.weekday);
      return day != 0 ? day : a.startMinute.compareTo(b.startMinute);
    });
    return result;
  }

  List<Course> coursesForDate(DateTime date) {
    final week = weekForDate(date);
    final result = courses
        .where((course) =>
            course.weekday == date.weekday && course.occursInWeek(week))
        .toList();
    result.sort((a, b) => a.startMinute.compareTo(b.startMinute));
    return result;
  }

  CourseOccurrence? nextCourse([DateTime? value]) {
    final now = value ?? DateTime.now();
    CourseOccurrence? nearest;
    for (var offset = 0; offset <= 28; offset++) {
      final day = dateOnly(now).add(Duration(days: offset));
      for (final course in coursesForDate(day)) {
        final start = day.add(Duration(minutes: course.startMinute));
        if (!start.isAfter(now)) continue;
        if (nearest == null || start.isBefore(nearest.start)) {
          nearest = CourseOccurrence(course: course, start: start);
        }
      }
      if (nearest != null) return nearest;
    }
    return nearest;
  }

  Future<void> load() async {
    final raw = _preferences.getString(_stateKey);
    if (raw == null || raw.isEmpty) return;
    try {
      final state = jsonDecode(raw);
      if (state is! Map) return;
      semesterStart = DateTime.tryParse('${state['semesterStart']}') ??
          mondayOf(DateTime.now());
      setupDone = state['setupDone'] == true;
      courses = (state['courses'] as List? ?? [])
          .map(Course.fromJson)
          .whereType<Course>()
          .toList();
      tasks = (state['tasks'] as List? ?? [])
          .map(TaskItem.fromJson)
          .whereType<TaskItem>()
          .toList();
      themeMode = switch (state['themeMode']) {
        'light' => ThemeMode.light,
        'dark' => ThemeMode.dark,
        _ => ThemeMode.system,
      };
    } on FormatException {
      setupDone = false;
      courses = [];
      tasks = [];
    }
  }

  Future<void> _save() async {
    final state = {
      'setupDone': setupDone,
      'semesterStart': semesterStart.toIso8601String(),
      'courses': courses.map((course) => course.toJson()).toList(),
      'tasks': tasks.map((task) => task.toJson()).toList(),
      'themeMode': themeMode.name,
    };
    await _preferences.setString(_stateKey, jsonEncode(state));
    notifyListeners();
  }

  String _newId() {
    final time = DateTime.now().microsecondsSinceEpoch.toRadixString(36);
    final suffix = _random.nextInt(1 << 32).toRadixString(36);
    return '$time-$suffix';
  }

  Future<void> completeSetup(DateTime start, {bool sample = false}) async {
    semesterStart = mondayOf(start);
    setupDone = true;
    if (sample && courses.isEmpty) _insertSample();
    await _save();
  }

  Future<void> setSemesterStart(DateTime value) async {
    semesterStart = mondayOf(value);
    await _save();
  }

  Future<void> setThemeMode(ThemeMode value) async {
    themeMode = value;
    await _save();
  }

  Future<void> saveCourse(Course course) async {
    final index = courses.indexWhere((item) => item.id == course.id);
    if (index < 0) {
      courses = [...courses, course];
    } else {
      final updated = [...courses];
      updated[index] = course;
      courses = updated;
    }
    await _save();
  }

  Course createCourse({
    required String name,
    String teacher = '',
    String location = '',
    required int weekday,
    required int startMinute,
    required int endMinute,
    required int startWeek,
    required int endWeek,
    int color = 0xFF2E7D32,
  }) {
    return Course(
      id: _newId(),
      name: name,
      teacher: teacher,
      location: location,
      weekday: weekday,
      startMinute: startMinute,
      endMinute: endMinute,
      startWeek: startWeek,
      endWeek: endWeek,
      color: color,
    );
  }

  Future<void> importCourses(List<Course> imported) async {
    final existing = courses.map((course) => course.id).toSet();
    final unique = imported.where((course) => !existing.contains(course.id));
    courses = [...courses, ...unique];
    await _save();
  }

  Future<void> deleteCourse(String id) async {
    courses = courses.where((course) => course.id != id).toList();
    await _save();
  }

  TaskItem createTask(
      {required String title, String note = '', DateTime? due}) {
    return TaskItem(id: _newId(), title: title, note: note, due: due);
  }

  Future<void> saveTask(TaskItem task) async {
    final index = tasks.indexWhere((item) => item.id == task.id);
    if (index < 0) {
      tasks = [...tasks, task];
    } else {
      final updated = [...tasks];
      updated[index] = task;
      tasks = updated;
    }
    await _save();
  }

  Future<void> toggleTask(String id) async {
    tasks = tasks
        .map((task) => task.id == id ? task.copyWith(done: !task.done) : task)
        .toList();
    await _save();
  }

  Future<void> deleteTask(String id) async {
    tasks = tasks.where((task) => task.id != id).toList();
    await _save();
  }

  Future<void> clearCourses() async {
    courses = [];
    await _save();
  }

  Future<void> resetAll() async {
    setupDone = false;
    semesterStart = mondayOf(DateTime.now());
    courses = [];
    tasks = [];
    themeMode = ThemeMode.system;
    await _save();
  }

  void _insertSample() {
    courses = [
      createCourse(
        name: '大学英语',
        teacher: '示例教师',
        location: '示例教学楼 A203',
        weekday: 1,
        startMinute: 8 * 60,
        endMinute: 9 * 60 + 35,
        startWeek: 1,
        endWeek: 16,
        color: 0xFF1565C0,
      ),
      createCourse(
        name: '高等数学',
        teacher: '示例教师',
        location: '示例教学楼 B106',
        weekday: 2,
        startMinute: 10 * 60,
        endMinute: 11 * 60 + 35,
        startWeek: 1,
        endWeek: 16,
        color: 0xFF6A1B9A,
      ),
      createCourse(
        name: '植物学基础',
        teacher: '示例教师',
        location: '示例实验楼 C301',
        weekday: 4,
        startMinute: 14 * 60,
        endMinute: 15 * 60 + 35,
        startWeek: 2,
        endWeek: 16,
        color: 0xFF2E7D32,
      ),
    ];
    tasks = [
      createTask(
        title: '检查并修改示例课表',
        note: '示例只用于体验，请换成自己的课程。',
        due: dateOnly(DateTime.now()).add(const Duration(days: 1)),
      ),
    ];
  }
}
