# USBデバッグ切替

USBデバッグをワンタップで ON/OFF するだけのAndroidアプリ。
常駐サービス・定期更新を一切持たないため、置いてあるだけでは端末のメモリもバッテリーも消費しない。

## 切り替え方法

- **クイック設定タイル**: 通知シェードの編集からタイルを追加。シェードを開いている間だけ動作し、閉じれば解放される
- **ホーム画面ウィジェット**: ホーム画面を長押しして 1x1 のトグルを配置。タップした瞬間だけ動いて終わる
- **アプリ画面のスイッチ**: 権限が付与済みなら、起動時の画面から直接切り替えられる

## 初回セットアップ

USBデバッグの切り替えには `WRITE_SECURE_SETTINGS` 権限が必要。この権限はアプリからは要求できないため、一度だけ手動で付与する。

PCから付与する場合(端末でUSBデバッグをONにして接続した状態で):

```
./gradlew assembleDebug
adb install --user 0 app/build/outputs/apk/debug/app-debug.apk
adb shell pm grant com.mt.usbdebugtoggle android.permission.WRITE_SECURE_SETTINGS
```

root端末の場合は、アプリ画面の「rootで権限を付与」ボタンから端末内だけで完結する。

一度付与すればアンインストールするまで有効。

## 注意

USBデバッグをOFFにしたまま本アプリをアンインストールすると、PCから接続できず権限を付与し直せなくなる。その場合は設定アプリの開発者向けオプションから手動でONに戻すこと。

また `adb shell settings put global adb_enabled 0` をPCから直接実行するのも危険で、実行した瞬間に接続が切れて元に戻せなくなる。OFFの操作は必ず端末側から行う。

## ライセンス

MIT License。詳細は [LICENSE](LICENSE) を参照。
