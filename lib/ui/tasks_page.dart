import 'package:material_ui/material_ui.dart';

import '../models.dart';
import '../store.dart';
import 'task_editor.dart';
import 'widgets.dart';

class TasksPage extends StatelessWidget {
  const TasksPage({super.key, required this.store});

  final CampusStore store;

  @override
  Widget build(BuildContext context) {
    final pending = store.tasks.where((task) => !task.done).toList()
      ..sort(_byDue);
    final completed = store.tasks.where((task) => task.done).toList();
    final progress =
        store.tasks.isEmpty ? 0.0 : completed.length / store.tasks.length;
    return ListView(
      padding: const EdgeInsets.fromLTRB(16, 8, 16, 96),
      children: [
        Card(
          child: Padding(
            padding: const EdgeInsets.all(18),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  '${completed.length} / ${store.tasks.length} 已完成',
                  style: Theme.of(context).textTheme.titleLarge?.copyWith(
                        fontWeight: FontWeight.w700,
                      ),
                ),
                const SizedBox(height: 12),
                LinearProgressIndicator(
                  value: progress,
                  minHeight: 8,
                  borderRadius: BorderRadius.circular(6),
                ),
              ],
            ),
          ),
        ),
        const SizedBox(height: 18),
        SectionTitle('进行中', action: Text('${pending.length} 项')),
        const SizedBox(height: 6),
        if (pending.isEmpty)
          const EmptyCard(
            icon: Icons.task_alt_rounded,
            title: '没有进行中的待办',
            message: '点击右下角记录作业、考试或其他事项。',
          )
        else
          ...pending.map((task) => _taskTile(context, task)),
        if (completed.isNotEmpty) ...[
          const SizedBox(height: 18),
          SectionTitle('已完成', action: Text('${completed.length} 项')),
          const SizedBox(height: 6),
          ...completed.map((task) => _taskTile(context, task)),
        ],
      ],
    );
  }

  Widget _taskTile(BuildContext context, TaskItem task) {
    return Dismissible(
      key: ValueKey(task.id),
      direction: DismissDirection.endToStart,
      background: Container(
        alignment: Alignment.centerRight,
        padding: const EdgeInsets.only(right: 22),
        margin: const EdgeInsets.symmetric(vertical: 3),
        decoration: BoxDecoration(
          color: Theme.of(context).colorScheme.errorContainer,
          borderRadius: BorderRadius.circular(12),
        ),
        child: const Icon(Icons.delete_outline_rounded),
      ),
      onDismissed: (_) {
        store.deleteTask(task.id);
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(
            content: Text('已删除“${task.title}”'),
            action: SnackBarAction(
              label: '撤销',
              onPressed: () => store.saveTask(task),
            ),
          ),
        );
      },
      child: Card(
        child: ListTile(
          leading: Checkbox(
            value: task.done,
            onChanged: (_) => store.toggleTask(task.id),
          ),
          title: Text(
            task.title,
            style: TextStyle(
              decoration: task.done ? TextDecoration.lineThrough : null,
            ),
          ),
          subtitle: Text(
            [taskDueLabel(task), if (task.note.isNotEmpty) task.note]
                .join('\n'),
          ),
          isThreeLine: task.note.isNotEmpty,
          onTap: () => showTaskEditor(context, store, task: task),
        ),
      ),
    );
  }

  int _byDue(TaskItem a, TaskItem b) {
    if (a.due == null && b.due == null) return 0;
    if (a.due == null) return 1;
    if (b.due == null) return -1;
    return a.due!.compareTo(b.due!);
  }
}
