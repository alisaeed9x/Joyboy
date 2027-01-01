package com.tttt.subtitler

import android.app.Activity

/** (v1505) نوافذ المفاتيح العامة: بتسأل المحرك المختار (كل محرك ليه شاشة مفاتيحه). محرك من غير مفاتيح: مفيش نافذة. */
fun Activity.showKeyGuide(onKey: (String) -> Unit) = EngineRegistry.current().keyGuide(this, onKey)
fun Activity.ensureKeysSoft(onDone: () -> Unit) = EngineRegistry.current().ensureKeysSoft(this, onDone)
fun Activity.ensureKeys(onDone: () -> Unit) = EngineRegistry.current().ensureKeys(this, onDone)
/** true = مفيش مفتاح للمحرك (النافذة اتفتحت ولازم المتصل يوقف)، وبعد الحفظ بينفّذ onSaved */
fun Activity.needKey(onSaved: () -> Unit): Boolean = EngineRegistry.current().needKey(this, onSaved)
