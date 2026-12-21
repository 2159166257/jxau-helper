import 'package:material_ui/material_ui.dart';
import 'package:intl/intl.dart';

import '../models.dart';
import '../store.dart';

class SetupPage extends StatefulWidget {
  const SetupPage({super.key, required this.store});

  final CampusStore store;

  @override
  State<SetupPage> createState() => _SetupPageState();
}

class _SetupPageState extends State<SetupPage> {
  late DateTime _semesterStart = mondayOf(DateTime.now());
  bool _sample = false;
  bool _saving = false;

  Future<void> _selectDate() async {
    final selected = await showDatePicker(
      context: context,
      initialDate: _semesterStart,
      firstDate: DateTime(2020),
      lastDate: DateTime(2035),
      helpText: '选择本学期第一周',
    );
    if (selected != null) setState(() => _semesterStart = mondayOf(selected));
  }

  Future<void> _start() async {
    if (_saving) return;
    setState(() => _saving = true);
    await widget.store.completeSetup(_semesterStart, sample: _sample);
    if (mounted) setState(() => _saving = false);
  }

  @override
  Widget build(BuildContext context) {
    final colors = Theme.of(context).colorScheme;
    return Scaffold(
      body: Container(
        decoration: BoxDecoration(
          gradient: LinearGradient(
            begin: Alignment.topCenter,
            end: Alignment.bottomCenter,
            colors: [colors.primaryContainer, colors.surface],
          ),
        ),
        child: SafeArea(
          child: Center(
            child: SingleChildScrollView(
              padding: const EdgeInsets.all(24),
              child: ConstrainedBox(
                constraints: const BoxConstraints(maxWidth: 480),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: [
                    const SizedBox(height: 24),
                    Icon(Icons.eco_rounded, size: 72, color: colors.primary),
                    const SizedBox(height: 16),
                    Text(
                      '青苗课表',
                      textAlign: TextAlign.center,
                      style:
                          Theme.of(context).textTheme.headlineMedium?.copyWith(
                                fontWeight: FontWeight.w800,
                              ),
                    ),
                    const SizedBox(height: 8),
                    Text(
                      '把课程、待办和校园入口放在一处',
                      textAlign: TextAlign.center,
                      style: TextStyle(color: colors.onSurfaceVariant),
                    ),
                    const SizedBox(height: 28),
                    Card(
                      child: Padding(
                        padding: const EdgeInsets.all(18),
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.stretch,
                          children: [
                            Text(
                              '本学期从哪一天开始',
                              style: Theme.of(context).textTheme.titleMedium,
                            ),
                            const SizedBox(height: 6),
                            const Text('选择第一周内的任意日期，将自动对齐到周一。'),
                            const SizedBox(height: 14),
                            OutlinedButton.icon(
                              onPressed: _selectDate,
                              icon: const Icon(Icons.calendar_month_rounded),
                              label: Text(
                                DateFormat('yyyy年M月d日').format(_semesterStart),
                              ),
                            ),
                            CheckboxListTile(
                              contentPadding: EdgeInsets.zero,
                              value: _sample,
                              onChanged: (value) =>
                                  setState(() => _sample = value ?? false),
                              title: const Text('载入示例课程'),
                              subtitle: const Text('仅用于体验，可逐条修改或删除'),
                              controlAffinity: ListTileControlAffinity.leading,
                            ),
                          ],
                        ),
                      ),
                    ),
                    const SizedBox(height: 18),
                    FilledButton.icon(
                      onPressed: _saving ? null : _start,
                      icon: _saving
                          ? const SizedBox(
                              width: 18,
                              height: 18,
                              child: CircularProgressIndicator(strokeWidth: 2),
                            )
                          : const Icon(Icons.arrow_forward_rounded),
                      label: const Text('开始使用'),
                    ),
                    const SizedBox(height: 18),
                    Text(
                      '非官方独立工具，与江西农业大学无隶属关系。\n'
                      '首版不登录教务系统，课程和待办仅保存在本机。',
                      textAlign: TextAlign.center,
                      style: Theme.of(context).textTheme.bodySmall?.copyWith(
                            color: colors.onSurfaceVariant,
                            height: 1.6,
                          ),
                    ),
                  ],
                ),
              ),
            ),
          ),
        ),
      ),
    );
  }
}
