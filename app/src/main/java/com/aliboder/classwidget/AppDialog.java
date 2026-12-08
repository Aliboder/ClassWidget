package com.aliboder.classwidget;

import android.app.Activity;

/**
 * 过渡垫片：旧 PreviewActivity 还在用这套静态 API。
 * ⚠️ S4 重写编辑器（PreviewActivity → StyleEditorActivity）后**删除本文件**。
 */
public final class AppDialog {

    private AppDialog() {
    }

    public interface Action {
        void run();
    }

    public static void show(Activity a, String title, String message, String okText,
                            Action onOk, String cancelText, Action onCancel) {
        Runnable ok = onOk == null ? null : onOk::run;
        Runnable cancel = onCancel == null ? null : onCancel::run;
        com.aliboder.classwidget.ui.common.AppDialog.choose(a, title, message, okText, ok, cancelText, cancel);
    }
}
