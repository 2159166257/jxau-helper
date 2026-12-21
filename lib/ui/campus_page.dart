import 'package:material_ui/material_ui.dart';
import 'package:url_launcher/url_launcher.dart';

import 'widgets.dart';

class CampusPage extends StatelessWidget {
  const CampusPage({super.key});

  static const links = [
    (
      title: '江西农业大学官网',
      subtitle: '学校新闻、通知与信息公开',
      url: 'https://www.jxau.edu.cn/',
      icon: Icons.account_balance_outlined,
    ),
    (
      title: '教务处',
      subtitle: '教学通知与教务信息',
      url: 'https://jwc.jxau.edu.cn/',
      icon: Icons.campaign_outlined,
    ),
    (
      title: '教务系统',
      subtitle: '在外部浏览器打开官方登录页面',
      url: 'https://jwgl.jxau.edu.cn/user/login',
      icon: Icons.menu_book_outlined,
    ),
    (
      title: '图书馆',
      subtitle: '馆藏与图书馆服务入口',
      url: 'https://library.jxau.edu.cn/',
      icon: Icons.local_library_outlined,
    ),
    (
      title: '融合门户',
      subtitle: '学校线上服务入口',
      url: 'https://portal.jxau.edu.cn/',
      icon: Icons.dashboard_outlined,
    ),
    (
      title: '本科就业信息',
      subtitle: '招聘与就业服务信息',
      url: 'http://jxndjy.jxau.edu.cn/',
      icon: Icons.work_outline_rounded,
    ),
  ];

  Future<void> _open(BuildContext context, String url) async {
    final opened = await launchUrl(
      Uri.parse(url),
      mode: LaunchMode.externalApplication,
    );
    if (!opened && context.mounted) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('没有可打开链接的浏览器')),
      );
    }
  }

  @override
  Widget build(BuildContext context) {
    final colors = Theme.of(context).colorScheme;
    return ListView(
      padding: const EdgeInsets.fromLTRB(16, 8, 16, 32),
      children: [
        Card(
          color: colors.primaryContainer,
          child: const Padding(
            padding: EdgeInsets.all(16),
            child: Row(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Icon(Icons.eco_outlined),
                SizedBox(width: 12),
                Expanded(
                  child: Text(
                    '青苗课表是非官方独立工具。以下入口均跳转对应官方网站，'
                    '本应用不接收或保存你的校园账号。',
                    style: TextStyle(height: 1.5),
                  ),
                ),
              ],
            ),
          ),
        ),
        const SizedBox(height: 18),
        const SectionTitle('常用校园入口'),
        const SizedBox(height: 6),
        ...links.map(
          (link) => Card(
            child: ListTile(
              leading: CircleAvatar(
                backgroundColor: colors.secondaryContainer,
                child: Icon(link.icon),
              ),
              title: Text(link.title),
              subtitle: Text(link.subtitle),
              trailing: const Icon(Icons.open_in_new_rounded, size: 20),
              onTap: () => _open(context, link.url),
            ),
          ),
        ),
        const SizedBox(height: 18),
        const Card(
          child: Padding(
            padding: EdgeInsets.all(16),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text('本地数据说明', style: TextStyle(fontWeight: FontWeight.w700)),
                SizedBox(height: 8),
                Text(
                  '课程和待办只保存在当前设备。卸载应用或清除应用数据会删除这些内容，'
                  '换机前请保留自己原始的 ICS 日历文件。',
                  style: TextStyle(height: 1.5),
                ),
              ],
            ),
          ),
        ),
      ],
    );
  }
}
