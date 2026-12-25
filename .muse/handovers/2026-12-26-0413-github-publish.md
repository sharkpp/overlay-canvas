# 引き継ぎ書 2026-12-26 04:13 — GitHub公開（v0.4.7）

- ユーザー指示: GitHubに公開したい。
- リポジトリ名 `overlay-canvas`（提案済み候補どおり、バージョン情報の
  リンクも既にこのURL）。公開に伴いバージョン情報の「（公開予定）」表記を
  外して v0.4.7（versionCode 15）に。なお VERSION 定数が v0.4.6 時点で
  0.4.5 のままだったので合わせて修正。
- 公開前確認: 作業ツリークリーン、branch main、署名鍵/APK は追跡対象外、
  ui-kit submodule は公開リポジトリ
  （github.com/sharkpp/android-ui-kitchen-sink、タグ v0.3.2 固定）を指す、
  全コミットの共同作成者トレーラーは sharkpp と
  Muse <muse@users.noreply.invalid> のみ、MIT LICENSE あり。
- テスト55件 PASS、ビルド・署名確認済み。
- 公開手順: リポジトリ専用デプロイキー
  （~/.ssh/id_ed25519_github_overlay-canvas）を生成し、ユーザーが
  GitHub側で空リポジトリ作成＋Deploy keys 登録（Allow write access）。
  その後 push し、リモートHEAD一致を確認する。
- Description 案: "Overlay widgets (clock, battery, network,
  notifications, images) on freely arranged canvases per orientation
  and app" / Topics 案: android, overlay, widget, java。
