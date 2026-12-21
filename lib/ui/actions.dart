import 'dart:convert';
import 'dart:io';

import 'package:file_picker/file_picker.dart';
import 'package:material_ui/material_ui.dart';

import '../ics.dart';
import '../store.dart';
import 'course_editor.dart';

Future<void> pickAndImportIcs(BuildContext context, CampusStore store) async {
  try {
    final selection = await FilePicker.platform.pickFiles(
      dialogTitle: '选择 ICS 日历文件',
      type: FileType.custom,
      allowedExtensions: ['ics'],
      withData: true,
    );
    if (selection == null || selection.files.isEmpty) return;
    final file = selection.files.single;
    final bytes = file.bytes ??
        (file.path == null ? null : await File(file.path!).readAsBytes());
    if (bytes == null) {
      throw const FormatException('无法读取所选文件');
    }
    final result = parseIcsCourses(utf8.decode(bytes), store.semesterStart);
    if (!context.mounted) return;
    if (result.courses.isEmpty) {
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text('没有可导入的课程，跳过 ${result.skipped} 项')),
      );
      return;
    }
    final before = store.courses.length;
    await store.importCourses(result.courses);
    if (!context.mounted) return;
    final added = store.courses.length - before;
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(
        content: Text(
          '新增 $added 门课程，重复 ${result.courses.length - added} 门，'
          '跳过 ${result.skipped} 项',
        ),
      ),
    );
  } on FormatException catch (error) {
    if (!context.mounted) return;
    ScaffoldMessenger.of(context)
        .showSnackBar(SnackBar(content: Text(error.message)));
  } catch (_) {
    if (!context.mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      const SnackBar(content: Text('导入失败，请确认文件是有效的 ICS 日历')),
    );
  }
}

Future<void> addCourse(BuildContext context, CampusStore store) {
  return showCourseEditor(context, store);
}
