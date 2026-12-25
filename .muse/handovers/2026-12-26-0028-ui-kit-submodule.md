# ui-kit を git submodule 方式へ移行（v0.4.6、2026-12-26）

- ユーザー指示: 既存アプリを全て git submodule 方式へ移行（ui-kit 利用10アプリ）。
- `ui-kit/` コピーを削除し、`vendor/android-ui-kitchen-sink` を
  https://github.com/sharkpp/android-ui-kitchen-sink.git の submodule として追加。
  固定先はタグ v0.3.2（4f5706e）。ローカルパスから追加して .gitmodules の
  URL を GitHub URL に書き換え sync 済み。
- build.sh の参照先を `vendor/android-ui-kitchen-sink/ui-kit/src` へ変更し、
  submodule 未初期化時は `git submodule update --init` を案内して止める
  チェックを追加。README/CHANGELOG 更新、パッチ版上げ。
- ui-kit ソースは従来コピーと同一のため挙動不変。ビルド・署名・既存テストは
  このコミット前に確認（結果はコミットメッセージと報告参照）。
- ローカルコミットのみ、未push。実機未確認（挙動不変のため表示確認のみ）。
