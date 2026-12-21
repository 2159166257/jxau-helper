import 'package:material_ui/material_ui.dart';
import 'package:intl/intl.dart';

import '../models.dart';
import '../store.dart';

Future<void> showTaskEditor(
  BuildContext context,
  CampusStore store, {
  TaskItem? task,
}) {
  return showDialog<void>(
    context: context,
    builder: (_) => TaskEditorDialog(store: store, task: task),
  );
}

class TaskEditorDialog extends StatefulWidget {
  const TaskEditorDialog({super.key, required this.store, this.task});

  final CampusStore store;
  final TaskItem? task;

  @override
  State<TaskEditorDialog> createState() => _TaskEditorDialogState();
}

class _TaskEditorDialogState extends State<TaskEditorDialog> {
  late final TextEditingController _title;
  late final TextEditingController _note;
  DateTime? _due;

  @override
  void initState() {
    super.initState();
    _title = TextEditingController(text: widget.task?.title);
    _note = TextEditingController(text: widget.task?.note);
    _due = widget.task?.due;
  }

  @override
  void dispose() {
    _title.dispose();
    _note.dispose();
    super.dispose();
  }

  Future<void> _pickDue() async {
    final selected = await showDatePicker(
      context: context,
      initialDate: _due ?? DateTime.now(),
      firstDate: DateTime(2020),
      lastDate: DateTime(2035),
    );
    if (selected != null) setState(() => _due = selected);
  }

  Future<void> _save() async {
    if (_title.text.trim().isEmpty) return;
    final existing = widget.task;
    final task = existing == null
        ? widget.store.createTask(
            title: _title.text.trim(),
            note: _note.text.trim(),
            due: _due,
          )
        : existing.copyWith(
            title: _title.text.trim(),
            note: _note.text.trim(),
            due: _due,
            clearDue: _due == null,
          );
    await widget.store.saveTask(task);
    if (mounted) Navigator.of(context).pop();
  }

  @override
  Widget build(BuildContext context) {
    return AlertDialog(
      title: Text(widget.task == null ? '添加待办' : '编辑待办'),
      content: SingleChildScrollView(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            TextField(
              controller: _title,
              autofocus: widget.task == null,
              maxLength: 60,
              decoration: const InputDecoration(labelText: '待办内容'),
            ),
            TextField(
              controller: _note,
              maxLength: 160,
              maxLines: 2,
              decoration: const InputDecoration(labelText: '备注（选填）'),
            ),
            ListTile(
              contentPadding: EdgeInsets.zero,
              leading: const Icon(Icons.event_outlined),
              title: Text(
                _due == null ? '设置截止日期' : DateFormat('yyyy年M月d日').format(_due!),
              ),
              trailing: _due == null
                  ? null
                  : IconButton(
                      tooltip: '清除日期',
                      onPressed: () => setState(() => _due = null),
                      icon: const Icon(Icons.close_rounded),
                    ),
              onTap: _pickDue,
            ),
          ],
        ),
      ),
      actions: [
        TextButton(
          onPressed: () => Navigator.of(context).pop(),
          child: const Text('取消'),
        ),
        FilledButton(onPressed: _save, child: const Text('保存')),
      ],
    );
  }
}
