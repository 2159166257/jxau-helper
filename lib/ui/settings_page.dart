import 'package:material_ui/material_ui.dart';
import 'package:intl/intl.dart';
import 'package:url_launcher/url_launcher.dart';

import '../store.dart';
import 'widgets.dart';

class SettingsPage extends StatelessWidget {
  const SettingsPage({super.key, required this.store});

  final CampusStore store;

  Future<void> _selectSemester(BuildContext context) async {
    final selected = await showDatePicker(
      context: context,
      initialDate: store.semesterStart,
      firstDate: DateTime(2020),
      lastDate: DateTime(2035),
      helpText: '选择本学期第一周',
    );
    if (selected != null) await store.setSemesterStart(selected);
  }

  Future<void> _confirm(
    BuildContext context, {
    required String title,
    required String message,
    required Future<void> Function() action,
  }) async {
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: Text(title),
        content: Text(message),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context, false),
            child: const Text('取消'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, true),
            child: const Text('确认'),
          ),
        ],
      ),
    );
    if (confirmed == true) await action();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('设置')),
      body: ListView(
        padding: const EdgeInsets.fromLTRB(16, 8, 16, 32),
        children: [
          const SectionTitle('学期'),
          Card(
            child: ListTile(
              leading: const Icon(Icons.calendar_month_outlined),
              title: const Text('第一周开始日期'),
              subtitle: Text(
                '${DateFormat('yyyy年M月d日').format(store.semesterStart)} · '
                '当前第 ${store.currentWeek} 周',
              ),
              onTap: () => _selectSemester(context),
            ),
          ),
          const SizedBox(height: 18),
          const SectionTitle('外观'),
          Card(
            child: RadioGroup<ThemeMode>(
              groupValue: store.themeMode,
              onChanged: (value) => store.setThemeMode(value!),
              child: const Column(
                children: [
                  RadioListTile<ThemeMode>(
                    value: ThemeMode.system,
                    title: Text('跟随系统'),
                    secondary: Icon(Icons.brightness_auto_outlined),
                  ),
                  RadioListTile<ThemeMode>(
                    value: ThemeMode.light,
                    title: Text('浅色'),
                    secondary: Icon(Icons.light_mode_outlined),
                  ),
                  RadioListTile<ThemeMode>(
                    value: ThemeMode.dark,
                    title: Text('深色'),
                    secondary: Icon(Icons.dark_mode_outlined),
                  ),
                ],
              ),
            ),
          ),
          const SizedBox(height: 18),
          const SectionTitle('数据管理'),
          Card(
            child: Column(
              children: [
                ListTile(
                  leading: const Icon(Icons.delete_sweep_outlined),
                  title: const Text('清空全部课程'),
                  subtitle: Text('当前保存 ${store.courses.length} 门课程'),
                  onTap: () => _confirm(
                    context,
                    title: '清空全部课程',
                    message: '课程将被删除，待办和学期设置会保留。',
                    action: store.clearCourses,
                  ),
                ),
                const Divider(height: 1),
                ListTile(
                  leading: const Icon(Icons.restart_alt_rounded),
                  title: const Text('重置应用'),
                  subtitle: const Text('删除课程、待办和全部本地设置'),
                  onTap: () => _confirm(
                    context,
                    title: '重置应用',
                    message: '此操作会删除本机保存的全部应用数据。',
                    action: () async {
                      await store.resetAll();
                      if (context.mounted) Navigator.of(context).pop();
                    },
                  ),
                ),
              ],
            ),
          ),
          const SizedBox(height: 18),
          const SectionTitle('关于'),
          Card(
            child: Column(
              children: [
                const ListTile(
                  leading: Icon(Icons.eco_outlined),
                  title: Text('青苗课表 0.1.0'),
                  subtitle: Text('独立、非官方的校园课表与待办工具'),
                ),
                ListTile(
                  leading: const Icon(Icons.code_rounded),
                  title: const Text('设计参考 newclass'),
                  subtitle: const Text('查看原开源项目与 MIT 许可证'),
                  onTap: () => launchUrl(
                    Uri.parse('https://github.com/adnogpu/newclass'),
                    mode: LaunchMode.externalApplication,
                  ),
                ),
                const Padding(
                  padding: EdgeInsets.fromLTRB(16, 0, 16, 16),
                  child: Text(
                    '本应用不使用学校校徽，不代表江西农业大学发布信息。'
                    '课程和待办仅保存在本机；校园入口由外部浏览器打开。',
                    style: TextStyle(height: 1.5),
                  ),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}
