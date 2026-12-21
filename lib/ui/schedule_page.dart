import 'package:material_ui/material_ui.dart';
import 'package:intl/intl.dart';

import '../models.dart';
import '../store.dart';
import 'actions.dart';
import 'course_editor.dart';
import 'widgets.dart';

class SchedulePage extends StatefulWidget {
  const SchedulePage({super.key, required this.store});

  final CampusStore store;

  @override
  State<SchedulePage> createState() => _SchedulePageState();
}

class _SchedulePageState extends State<SchedulePage> {
  late int _week = widget.store.currentWeek.clamp(1, 40);

  @override
  Widget build(BuildContext context) {
    final courses = widget.store.coursesForWeek(_week);
    final weekStart = widget.store.dateFor(_week, 1);
    final weekEnd = widget.store.dateFor(_week, 7);
    return Column(
      children: [
        Padding(
          padding: const EdgeInsets.symmetric(horizontal: 10),
          child: Row(
            children: [
              IconButton(
                tooltip: '上一周',
                onPressed: _week <= 1 ? null : () => _changeWeek(-1),
                icon: const Icon(Icons.chevron_left_rounded),
              ),
              Expanded(
                child: InkWell(
                  onTap: () => setState(
                    () => _week = widget.store.currentWeek.clamp(1, 40),
                  ),
                  borderRadius: BorderRadius.circular(12),
                  child: Padding(
                    padding: const EdgeInsets.symmetric(vertical: 6),
                    child: Column(
                      children: [
                        Text(
                          '第 $_week 周',
                          style:
                              Theme.of(context).textTheme.titleMedium?.copyWith(
                                    fontWeight: FontWeight.w700,
                                  ),
                        ),
                        Text(
                          '${DateFormat('M/d').format(weekStart)} – '
                          '${DateFormat('M/d').format(weekEnd)}',
                          style: Theme.of(context).textTheme.bodySmall,
                        ),
                      ],
                    ),
                  ),
                ),
              ),
              IconButton(
                tooltip: '下一周',
                onPressed: _week >= 40 ? null : () => _changeWeek(1),
                icon: const Icon(Icons.chevron_right_rounded),
              ),
              IconButton(
                tooltip: '导入 ICS 日历',
                onPressed: () => pickAndImportIcs(context, widget.store),
                icon: const Icon(Icons.file_open_outlined),
              ),
            ],
          ),
        ),
        Expanded(
          child: courses.isEmpty
              ? ListView(
                  padding: const EdgeInsets.all(16),
                  children: [
                    EmptyCard(
                      icon: Icons.calendar_view_week_outlined,
                      title: '这一周还没有课程',
                      message: '点击右下角添加，或导入包含课程的 ICS 日历文件。',
                      action: FilledButton.tonalIcon(
                        onPressed: () => addCourse(context, widget.store),
                        icon: const Icon(Icons.add_rounded),
                        label: const Text('添加课程'),
                      ),
                    ),
                  ],
                )
              : _WeekGrid(
                  store: widget.store,
                  week: _week,
                  courses: courses,
                ),
        ),
      ],
    );
  }

  void _changeWeek(int delta) {
    setState(() => _week = (_week + delta).clamp(1, 40));
  }
}

class _WeekGrid extends StatelessWidget {
  const _WeekGrid({
    required this.store,
    required this.week,
    required this.courses,
  });

  final CampusStore store;
  final int week;
  final List<Course> courses;

  @override
  Widget build(BuildContext context) {
    final times = <String>{};
    for (final course in courses) {
      times.add('${course.startMinute}-${course.endMinute}');
    }
    final rows = times.map((value) {
      final parts = value.split('-');
      return (start: int.parse(parts[0]), end: int.parse(parts[1]));
    }).toList()
      ..sort((a, b) => a.start.compareTo(b.start));
    const dayNames = ['一', '二', '三', '四', '五', '六', '日'];
    const timeWidth = 62.0;
    const dayWidth = 118.0;

    return SingleChildScrollView(
      padding: const EdgeInsets.only(bottom: 92),
      child: SingleChildScrollView(
        scrollDirection: Axis.horizontal,
        padding: const EdgeInsets.symmetric(horizontal: 8),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              children: [
                const SizedBox(width: timeWidth),
                for (var day = 1; day <= 7; day++)
                  SizedBox(
                    width: dayWidth,
                    child: Column(
                      children: [
                        Text('周${dayNames[day - 1]}'),
                        Text(
                          DateFormat('M/d').format(store.dateFor(week, day)),
                          style: Theme.of(context).textTheme.bodySmall,
                        ),
                      ],
                    ),
                  ),
              ],
            ),
            const SizedBox(height: 8),
            for (final row in rows)
              Row(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  SizedBox(
                    width: timeWidth,
                    height: 114,
                    child: Padding(
                      padding: const EdgeInsets.only(top: 8),
                      child: Column(
                        children: [
                          Text(
                            minutesLabel(row.start),
                            style: Theme.of(context).textTheme.bodySmall,
                          ),
                          Text(
                            minutesLabel(row.end),
                            style:
                                Theme.of(context).textTheme.bodySmall?.copyWith(
                                      color: Theme.of(context)
                                          .colorScheme
                                          .onSurfaceVariant,
                                    ),
                          ),
                        ],
                      ),
                    ),
                  ),
                  for (var day = 1; day <= 7; day++)
                    SizedBox(
                      width: dayWidth,
                      height: 114,
                      child: _DayCell(
                        store: store,
                        courses: courses
                            .where((course) =>
                                course.weekday == day &&
                                course.startMinute == row.start &&
                                course.endMinute == row.end)
                            .toList(),
                      ),
                    ),
                ],
              ),
          ],
        ),
      ),
    );
  }
}

class _DayCell extends StatelessWidget {
  const _DayCell({required this.store, required this.courses});

  final CampusStore store;
  final List<Course> courses;

  @override
  Widget build(BuildContext context) {
    if (courses.isEmpty) {
      return Container(
        margin: const EdgeInsets.all(3),
        decoration: BoxDecoration(
          color: Theme.of(context).colorScheme.surfaceContainerLowest,
          borderRadius: BorderRadius.circular(10),
        ),
      );
    }
    return Column(
      children: courses.map((course) {
        final color = Color(course.color);
        return Expanded(
          child: Padding(
            padding: const EdgeInsets.all(3),
            child: Material(
              color: color.withAlpha(28),
              borderRadius: BorderRadius.circular(10),
              child: InkWell(
                onTap: () => showCourseEditor(context, store, course: course),
                borderRadius: BorderRadius.circular(10),
                child: Container(
                  width: double.infinity,
                  padding: const EdgeInsets.all(7),
                  decoration: BoxDecoration(
                    border: Border(left: BorderSide(color: color, width: 3)),
                  ),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        course.name,
                        maxLines: 2,
                        overflow: TextOverflow.ellipsis,
                        style: Theme.of(context).textTheme.bodySmall?.copyWith(
                              fontWeight: FontWeight.w700,
                              color: color,
                            ),
                      ),
                      const Spacer(),
                      Text(
                        course.location.isEmpty ? '未填地点' : course.location,
                        maxLines: 2,
                        overflow: TextOverflow.ellipsis,
                        style: Theme.of(context).textTheme.labelSmall,
                      ),
                    ],
                  ),
                ),
              ),
            ),
          ),
        );
      }).toList(),
    );
  }
}
