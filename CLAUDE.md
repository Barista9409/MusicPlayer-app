# このリポジトリについて

- 重要なデータ（署名鍵の情報、Secrets の名前、パッケージ名、リリース手順、外部データとライセンス、大事な決めごと）が変わったら、Barista9409/Keywords の apps/musicplayer/README.md（Secrets の値は SECRETS.md）も更新する
- 安定版(x.y.0)の changelog には「🎉 安定版をお届けします」に続けて、前の安定版より後の変更点を全部書く(1 行だけだと、開発版から更新した人に内容が見えない)。書いてある安定版では、リリースの説明(build.yml)とアプリ内の「新しくなったところ」(Changelog.collapse)は開発版の分を重ねて出さない
- 版を上げる前に、今の版(build.gradle.kts と changelog.txt の先頭)を確かめる。NewPipe の自動更新が版を 1 つ上げていることがある

## 共通の知識（knowledge）
- 作業を始めるとき、非公開の Barista9409/knowledge を用意して（なければ `add_repo` で push できる形で追加し、clone。あれば `git pull`）、`README.md` と `rules.md` を読む。`topics/` は関係するものだけ読む
- ほかのアプリでも役に立つことが分かったら、knowledge の README の書き方に従って書き、push する（許可は取らなくてよい）
- knowledge が使えないときは、そのことを一言伝えて作業を続ける。公開リポジトリに knowledge の中身を写さない
