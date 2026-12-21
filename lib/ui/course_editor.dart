import 'package:material_ui/material_ui.dart';
import 'package:flutter/services.dart';

import '../models.dart';
import '../store.dart';

Future<void> showCourseEditor(
  BuildContext context,
  CampusStore store, {
  Course? course,
}) {
  return Navigator.of(context).push(
    MaterialPageRoute<void>(
      fullscreenDialog: true,
      builder: (_) => CourseEditorPage(store: store, course: course),
    ),
  );
}

class CourseEditorPage extends StatefulWidget {
  const CourseEditorPage({super.key, required this.store, this.course});

  final CampusStore store;
  final Course? course;

  @override
  State<CourseEditorPage> createState() => _CourseEditorPageState();
}

class _CourseEditorPageState extends State<CourseEditorPage> {
  final _formKey = GlobalKey<FormState>();
  late final TextEditingController _name;
  late final TextEditingController _teacher;
  late final TextEditingController _location;
  late final TextEditingController _startWeek;
  late final TextEditingController _endWeek;
  late int _weekday;
  late TimeOfDay _start;
  late TimeOfDay _end;
  late int _color;
  bool _saving = false;

  bool get _editing => widget.course != null;

  @override
  void initState() {
    super.initState();
    final course = widget.course;
    _name = TextEditingController(text: course?.name);
    _teacher = TextEditingController(text: course?.teacher);
    _location = TextEditingController(text: course?.location);
    _startWeek = TextEditingController(
      text: '${course?.startWeek ?? widget.store.currentWeek.clamp(1, 40)}',
    );
    _endWeek = TextEditingController(text: '${course?.endWeek ?? 16}');
    _weekday = course?.weekday ?? DateTime.now().weekday;
    _start = _fromMinutes(course?.startMinute ?? 8 * 60);
    _end = _fromMinutes(course?.endMinute ?? 9 * 60 + 35);
    _color = course?.color ?? courseColors.first.toARGB32();
  }

  TimeOfDay _fromMinutes(int value) =>
      TimeOfDay(hour: value ~/ 60, minute: value % 60);

  int _minutes(TimeOfDay value) => value.hour * 60 + value.minute;

  @override
  void dispose() {
    _name.dispose();
    _teacher.dispose();
    _location.dispose();
    _startWeek.dispose();
    _endWeek.dispose();
    super.dispose();
  }

  Future<void> _pickTime(bool start) async {
    final selected = await showTimePicker(
      context: context,
      initialTime: start ? _start : _end,
    );
    if (selected == null) return;
    setState(() {
      if (start) {
        _start = selected;
      } else {
        _end = selected;
      }
    });
  }

  Future<void> _save() async {
    if (!_formKey.currentState!.validate() || _saving) return;
    if (_minutes(_start) >= _minutes(_end)) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('下课时间必须晚于上课时间')),
      );
      return;
    }
    final first = int.parse(_startWeek.text);
    final last = int.parse(_endWeek.text);
    if (last < first) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('结束周不能早于开始周')),
      );
      return;
    }
    setState(() => _saving = true);
    final existing = widget.course;
    final course = existing == null
        ? widget.store.createCourse(
            name: _name.text.trim(),
            teacher: _teacher.text.trim(),
            location: _location.text.trim(),
            weekday: _weekday,
            startMinute: _minutes(_start),
            endMinute: _minutes(_end),
            startWeek: first,
            endWeek: last,
            color: _color,
          )
        : existing.copyWith(
            name: _name.text.trim(),
            teacher: _teacher.text.trim(),
            location: _location.text.trim(),
            weekday: _weekday,
            startMinute: _minutes(_start),
            endMinute: _minutes(_end),
            startWeek: first,
            endWeek: last,
            color: _color,
          );
    await widget.store.saveCourse(course);
    if (mounted) Navigator.of(context).pop();
  }

  Future<void> _delete() async {
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('删除这门课程'),
        content: Text('将删除“${widget.course!.name}”的全部周次。'),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context, false),
            child: const Text('取消'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, true),
            child: const Text('删除'),
          ),
        ],
      ),
    );
    if (confirmed != true) return;
    await widget.store.deleteCourse(widget.course!.id);
    if (mounted) Navigator.of(context).pop();
  }

  @override
  Widget build(BuildContext context) {
    const weekdays = ['周一', '周二', '周三', '周四', '周五', '周六', '周日'];
    return Scaffold(
      appBar: AppBar(
        title: Text(_editing ? '编辑课程' : '添加课程'),
        actions: [
          if (_editing)
            IconButton(
              tooltip: '删除课程',
              onPressed: _delete,
              icon: const Icon(Icons.delete_outline_rounded),
            ),
        ],
      ),
      body: Form(
        key: _formKey,
        child: ListView(
          padding: const EdgeInsets.all(18),
          children: [
            TextFormField(
              controller: _name,
              autofocus: !_editing,
              maxLength: 40,
              decoration: const InputDecoration(
                labelText: '课程名称',
                prefixIcon: Icon(Icons.menu_book_outlined),
              ),
              validator: (value) =>
                  value == null || value.trim().isEmpty ? '请输入课程名称' : null,
            ),
            const SizedBox(height: 12),
            TextFormField(
              controller: _teacher,
              maxLength: 30,
              decoration: const InputDecoration(
                labelText: '教师（选填）',
                prefixIcon: Icon(Icons.person_outline_rounded),
              ),
            ),
            const SizedBox(height: 12),
            TextFormField(
              controller: _location,
              maxLength: 50,
              decoration: const InputDecoration(
                labelText: '上课地点（选填）',
                prefixIcon: Icon(Icons.location_on_outlined),
              ),
            ),
            const SizedBox(height: 18),
            DropdownButtonFormField<int>(
              initialValue: _weekday,
              decoration: const InputDecoration(labelText: '星期'),
              items: [
                for (var index = 0; index < weekdays.length; index++)
                  DropdownMenuItem(
                      value: index + 1, child: Text(weekdays[index])),
              ],
              onChanged: (value) => setState(() => _weekday = value ?? 1),
            ),
            const SizedBox(height: 12),
            Row(
              children: [
                Expanded(
                  child: OutlinedButton.icon(
                    onPressed: () => _pickTime(true),
                    icon: const Icon(Icons.schedule_outlined),
                    label: Text('上课 ${_start.format(context)}'),
                  ),
                ),
                const SizedBox(width: 10),
                Expanded(
                  child: OutlinedButton.icon(
                    onPressed: () => _pickTime(false),
                    icon: const Icon(Icons.schedule_outlined),
                    label: Text('下课 ${_end.format(context)}'),
                  ),
                ),
              ],
            ),
            const SizedBox(height: 18),
            Row(
              children: [
                Expanded(
                  child: TextFormField(
                    controller: _startWeek,
                    keyboardType: TextInputType.number,
                    inputFormatters: [FilteringTextInputFormatter.digitsOnly],
                    decoration: const InputDecoration(labelText: '开始周'),
                    validator: _weekValidator,
                  ),
                ),
                const SizedBox(width: 12),
                Expanded(
                  child: TextFormField(
                    controller: _endWeek,
                    keyboardType: TextInputType.number,
                    inputFormatters: [FilteringTextInputFormatter.digitsOnly],
                    decoration: const InputDecoration(labelText: '结束周'),
                    validator: _weekValidator,
                  ),
                ),
              ],
            ),
            const SizedBox(height: 22),
            Text('课程颜色', style: Theme.of(context).textTheme.titleSmall),
            const SizedBox(height: 8),
            Wrap(
              spacing: 10,
              runSpacing: 8,
              children: [
                for (final color in courseColors)
                  InkWell(
                    onTap: () => setState(() => _color = color.toARGB32()),
                    borderRadius: BorderRadius.circular(24),
                    child: Container(
                      width: 42,
                      height: 42,
                      decoration: BoxDecoration(
                        color: color,
                        shape: BoxShape.circle,
                        border: Border.all(
                          color: _color == color.toARGB32()
                              ? Theme.of(context).colorScheme.onSurface
                              : Colors.transparent,
                          width: 3,
                        ),
                      ),
                      child: _color == color.toARGB32()
                          ? const Icon(Icons.check, color: Colors.white)
                          : null,
                    ),
                  ),
              ],
            ),
            const SizedBox(height: 28),
            FilledButton.icon(
              onPressed: _saving ? null : _save,
              icon: const Icon(Icons.check_rounded),
              label: Text(_editing ? '保存修改' : '添加课程'),
            ),
          ],
        ),
      ),
    );
  }

  String? _weekValidator(String? value) {
    final week = int.tryParse(value ?? '');
    if (week == null || week < 1 || week > 40) return '请输入 1–40 周';
    return null;
  }
}
