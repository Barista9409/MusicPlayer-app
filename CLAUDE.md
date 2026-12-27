# このリポジトリについて

- 重要なデータ（署名鍵の情報、Secrets の名前、パッケージ名、リリース手順、外部データとライセンス、大事な決めごと）が変わったら、Barista9409/Keywords の apps/musicplayer/README.md（Secrets の値は SECRETS.md）も更新する
- 安定版(x.y.0)の changelog は「🎉 安定版をお届けします」だけでよい。リリースの説明とアプリ内の「新しくなったところ」には、前の安定版より後の開発版の変更点が自動でまとまって入る(build.yml と Changelog.forVersion)
- 版を上げる前に、今の版(build.gradle.kts と changelog.txt の先頭)を確かめる。NewPipe の自動更新が版を 1 つ上げていることがある

## 共通の知識（knowledge）
- 作業を始めるとき、非公開の Barista9409/knowledge を用意して（なければ `add_repo` で push できる形で追加し、clone。あれば `git pull`）、`README.md` と `rules.md` を読む。`topics/` は関係するものだけ読む
- ほかのアプリでも役に立つことが分かったら、knowledge の README の書き方に従って書き、push する（許可は取らなくてよい）
- knowledge が使えないときは、そのことを一言伝えて作業を続ける。公開リポジトリに knowledge の中身を写さない
