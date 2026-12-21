import 'package:flutter_test/flutter_test.dart';
import 'package:qingmiao_campus/models.dart';
import 'package:qingmiao_campus/store.dart';
import 'package:shared_preferences/shared_preferences.dart';

void main() {
  test('课程和待办可以从本地状态恢复', () async {
    SharedPreferences.setMockInitialValues({});
    final preferences = await SharedPreferences.getInstance();
    final store = CampusStore(preferences);
    await store.completeSetup(DateTime(2026, 9, 9), sample: true);
    final task = store.createTask(title: '提交实验报告');
    await store.saveTask(task);
    await store.toggleTask(task.id);

    final restored = CampusStore(preferences);
    await restored.load();
    expect(restored.setupDone, isTrue);
    expect(restored.semesterStart, DateTime(2026, 9, 7));
    expect(restored.courses, hasLength(3));
    final saved = restored.tasks.firstWhere((item) => item.title == '提交实验报告');
    expect(saved.done, isTrue);
  });

  test('非法课程 JSON 会被丢弃', () {
    final valid = Course(
      id: 'one',
      name: '植物学',
      teacher: '',
      location: '',
      weekday: 1,
      startMinute: 480,
      endMinute: 575,
      startWeek: 1,
      endWeek: 16,
    );
    expect(Course.fromJson(valid.toJson())?.name, '植物学');
    expect(Course.fromJson({...valid.toJson(), 'endMinute': 470}), isNull);
    expect(Course.fromJson({...valid.toJson(), 'weekday': 8}), isNull);
  });
}
