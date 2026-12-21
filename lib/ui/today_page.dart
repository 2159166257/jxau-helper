import 'package:material_ui/material_ui.dart';
import 'package:intl/intl.dart';

import '../models.dart';
import '../store.dart';
import 'actions.dart';
import 'course_editor.dart';
import 'task_editor.dart';
import 'widgets.dart';

class TodayPage extends StatelessWidget {
  const TodayPage({super.key, required this.store});

  final CampusStore store;

  @override
  Widget build(BuildContext context) {
    final now = DateTime.now();
    final today = store.coursesForDate(now);
    final next = store.nextCourse(now);
    final pending = store.tasks.where((task) => !task.done).toList()
      ..sort((a, b) {
        if (a.due == null) return 1;
        if (b.due == null) return -1;
        return a.due!.compareTo(b.due!);
      });
    final colors = Theme.of(context).colorScheme;
    const weekNames = ['周一', '周二', '周三', '周四', '周五', '周六', '周日'];

    return ListView(
      padding: const EdgeInsets.fromLTRB(16, 8, 16, 96),
      children: [
        Container(
          padding: const EdgeInsets.all(20),
          decoration: BoxDecoration(
            gradient: LinearGradient(
              colors: [colors.primary, colors.tertiary],
              begin: Alignment.topLeft,
              end: Alignment.bottomRight,
            ),
            borderRadius: BorderRadius.circular(24),
          ),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                '${DateFormat('M月d日').format(now)} · ${weekNames[now.weekday - 1]}',
                style: TextStyle(color: colors.onPrimary.withAlpha(220)),
              ),
              const SizedBox(height: 10),
              Text(
                next == null ? '近期没有课程安排' : _nextLabel(next),
                style: Theme.of(context).textTheme.headlineSmall?.copyWith(
                      color: colors.onPrimary,
                      fontWeight: FontWeight.w800,
                    ),
              ),
              if (next != null) ...[
                const SizedBox(height: 8),
                Text(
                  '${DateFormat('M月d日').format(next.start)} '
                  '${minutesLabel(next.course.startMinute)} · '
                  '${next.course.location.isEmpty ? '地点未填写' : next.course.location}',
                  style: TextStyle(color: colors.onPrimary.withAlpha(230)),
                ),
              ],
              const SizedBox(height: 16),
              LinearProgressIndicator(
                value: (store.currentWeek / 20).clamp(0, 1).toDouble(),
                backgroundColor: colors.onPrimary.withAlpha(45),
                color: colors.onPrimary,
                borderRadius: BorderRadius.circular(4),
              ),
              const SizedBox(height: 6),
              Text(
                store.currentWeek < 1
                    ? '距开学还有 ${mondayOf(store.semesterStart).difference(dateOnly(now)).inDays} 天'
                    : '当前第 ${store.currentWeek} 周 · 按 20 周显示学期进度',
                style: TextStyle(color: colors.onPrimary.withAlpha(220)),
              ),
            ],
          ),
        ),
        const SizedBox(height: 18),
        Row(
          children: [
            Expanded(
              child: FilledButton.tonalIcon(
                onPressed: () => addCourse(context, store),
                icon: const Icon(Icons.add_rounded),
                label: const Text('添加课程'),
              ),
            ),
            const SizedBox(width: 10),
            Expanded(
              child: OutlinedButton.icon(
                onPressed: () => pickAndImportIcs(context, store),
                icon: const Icon(Icons.calendar_month_outlined),
                label: const Text('导入 ICS'),
              ),
            ),
          ],
        ),
        const SizedBox(height: 22),
        SectionTitle('今日课程', action: Text('${today.length} 门')),
        const SizedBox(height: 8),
        if (today.isEmpty)
          EmptyCard(
            icon: Icons.free_breakfast_outlined,
            title: '今天没有课',
            message: store.courses.isEmpty
                ? '先添加课程，或导入自己导出的 ICS 日历。'
                : '可以休息一下，也可以检查本周课表。',
            action: store.courses.isEmpty
                ? TextButton.icon(
                    onPressed: () => addCourse(context, store),
                    icon: const Icon(Icons.add_rounded),
                    label: const Text('添加第一门课'),
                  )
                : null,
          )
        else
          ...today.map(
            (course) => CourseTile(
              course: course,
              onTap: () => showCourseEditor(context, store, course: course),
            ),
          ),
        const SizedBox(height: 18),
        SectionTitle(
          '待办',
          action: TextButton.icon(
            onPressed: () => showTaskEditor(context, store),
            icon: const Icon(Icons.add_rounded),
            label: const Text('添加'),
          ),
        ),
        if (pending.isEmpty)
          const Card(
            child: ListTile(
              leading: Icon(Icons.check_circle_outline_rounded),
              title: Text('待办已完成'),
              subtitle: Text('新的作业和事项会显示在这里。'),
            ),
          )
        else
          ...pending.take(3).map(
                (task) => Card(
                  child: ListTile(
                    leading: IconButton(
                      onPressed: () => store.toggleTask(task.id),
                      icon: const Icon(Icons.radio_button_unchecked_rounded),
                    ),
                    title: Text(task.title),
                    subtitle: Text(taskDueLabel(task)),
                    onTap: () => showTaskEditor(context, store, task: task),
                  ),
                ),
              ),
      ],
    );
  }

  String _nextLabel(CourseOccurrence occurrence) {
    final now = DateTime.now();
    final days = dateOnly(occurrence.start).difference(dateOnly(now)).inDays;
    if (days == 0) {
      final minutes = occurrence.start.difference(now).inMinutes;
      if (minutes < 60) return '${occurrence.course.name} · $minutes 分钟后';
      return '${occurrence.course.name} · ${(minutes / 60).floor()} 小时后';
    }
    if (days == 1) return '${occurrence.course.name} · 明天';
    return '${occurrence.course.name} · $days 天后';
  }
}
