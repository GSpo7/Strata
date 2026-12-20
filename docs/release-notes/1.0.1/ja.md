# Strata 1.0.1

Strata は無料・オープンソースの Android ファイルマネージャーです。複数ペインの閲覧、アーカイブ、APK / DEX ツール、コードエディター、ネットワークストレージ、暗号化保管庫を備え、広告・アカウント・トラッキングはありません。

このリリースではエディターの構文ハイライトを修正し、アプリ内アップデートのダウンロードを高速化しました。

## 修正と改善

- **HTML と MT 構文ハイライト** — `<script>` ブロックを含む HTML ファイルを開いても、ドキュメント全体のハイライトが失われなくなりました。同梱の JavaScript 文法における Java 専用の文字プロパティは Oniguruma 互換の形式に変換され、ゼロ文字に一致しうる match ルールはトークナイザーが止まらないようスキップされ、Lyrics・MT-Syntax・Python・Rust・TOML の各文法にあるエディターの正規表現エンジンで非対応の可変長後読みが書き換えられました。JavaScript のプロパティアクセスとモジュール別名の規則も再び正しくハイライトされます。
- **アップデートのダウンロード** — 4 MiB 以上のファイルは 32 本の並列 HTTP Range 接続でダウンロードし進捗を集計するようになりました。サーバーが Range に対応しない場合は従来どおり単一ストリームにフォールバックします。

## 動作要件

- Android 7.0（API 24）以上。
- arm64-v8a、armeabi-v7a または x86_64。
- Root・Shizuku・Dhizuku の機能は端末に依存します。Dhizuku によるアプリ制御とインストールには Android 8.0 以上と動作する Dhizuku 環境が必要です。

## インストール

1. Releases から端末の ABI に合う APK をダウンロードします。
2. 上流の Strata がインストールされている場合は先にアンインストールします。このフォークは別の鍵で署名されています。アンインストール前にデータをバックアップしてください。
3. インストールして開きます。

## ABI の選択

端末に合うパッケージを選んでください。不明な場合は `arm64-v8a` または `universal` を選びます。

| ABI | 端末 | ダウンロード |
|---|---|---|
| `arm64-v8a` | 最近のほとんどのスマートフォン | [download](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-arm64-v8a.apk) |
| `armeabi-v7a` | 古い 32 ビットスマートフォン | [download](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-armeabi-v7a.apk) |
| `x86_64` | エミュレーターと Chromebook | [download](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-x86_64.apk) |
| `universal` | すべての ABI、ファイルサイズ大 | [download](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-universal.apk) |

ビルドはすべて同じ署名鍵を使用します。ダウンロードは `SHA256SUMS.md` で検証できます。

## リンク

- [すべてのリリース](https://github.com/disbishxb/Strata/releases)
- [ソースコード](https://github.com/disbishxb/Strata)
- [問題を報告](https://github.com/disbishxb/Strata/issues)
- [上流 Strata](https://github.com/CluvexStudio/Strata) をベースにしています · AGPL-3.0
