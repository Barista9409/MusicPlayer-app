# このリポジトリについて

- 重要なデータ（署名鍵の情報、Secrets の名前、パッケージ名、リリース手順、外部データとライセンス、大事な決めごと）が変わったら、Barista9409/Keywords の apps/musicplayer/README.md（Secrets の値は SECRETS.md）も更新する
- 安定版(x.y.0)の changelog は「🎉 安定版をお届けします」だけでよい。リリースの説明とアプリ内の「新しくなったところ」には、前の安定版より後の開発版の変更点が自動でまとまって入る(build.yml と Changelog.forVersion)
- 版を上げる前に、今の版(build.gradle.kts と changelog.txt の先頭)を確かめる。NewPipe の自動更新が版を 1 つ上げていることがある
