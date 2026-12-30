# خريطة المستودع

> الفحص ساكن على v2360/v2361 (31/12). مفيش compile ولا تجربة على جهاز. دي **جولة أولى** مش مراجعة كاملة.

| الموديول | ملفات kt | java | أسطر kt+java |
|---|---|---|---|
| app | 564 | 19 | 140,886 |
| clint (متصفح + تحميل، Compose) | 648 | 0 | 113,290 |
| meetube (محرك يوتيوب) | 204 | 346 | 68,947 |
| skipii | 51 | 0 | 25,453 |
| nvplayer | 58 | 0 | 21,288 |
| desktop / dev-tests | 9 | 34 | 1,163 |

- الموديولات في `settings.gradle.kts`: app، clint، nvplayer، وأجزاء meetube. **skipii مش معمول له include** (كود موجود على القرص ومش في البيلد).
- أكبر ملفات app: Player.kt (11,922) · TvHome.kt (3,717) · EngGemEngine.kt (3,339) · YtProUi.kt (3,091) · YtWatch.kt (2,466) · Main.kt (2,245).
- سيرفرات على الشبكة المحلية: TvLink/LinkHttp، CastServer، FtWeb، TypeServer، وUDP للاكتشاف.
