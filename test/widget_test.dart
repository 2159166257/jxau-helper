import 'package:flutter_test/flutter_test.dart';
import 'package:qingmiao_campus/main.dart';
import 'package:qingmiao_campus/store.dart';
import 'package:shared_preferences/shared_preferences.dart';

void main() {
  testWidgets('首次设置后进入今日页面', (tester) async {
    SharedPreferences.setMockInitialValues({});
    final preferences = await SharedPreferences.getInstance();
    final store = CampusStore(preferences);
    await store.load();

    await tester.pumpWidget(QingmiaoApp(store: store));
    expect(find.text('把课程、待办和校园入口放在一处'), findsOneWidget);

    await tester.tap(find.text('载入示例课程'));
    await tester.tap(find.text('开始使用'));
    await tester.pumpAndSettle();

    expect(store.setupDone, isTrue);
    expect(store.courses, hasLength(3));
    expect(find.text('今日课程'), findsOneWidget);
    expect(find.text('课表'), findsOneWidget);
  });
}
