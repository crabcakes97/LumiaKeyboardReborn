import { nativeKeyboard } from '../ime/NativeKeyboard';
import { alphabet, languages, keyWeight } from '../core/KeyboardState';
import { categories, emojiPage, EmojiCategory } from '../core/EmojiCatalog';

@Entry
@Component
struct LumiaKeyboard {
  @StorageLink('cronchShift') shifted: boolean = false;
  @StorageLink('cronchCaps') caps: boolean = false;
  @StorageLink('cronchSymbols') symbols: boolean = false;
  @StorageLink('cronchEmoji') emoji: boolean = false;
  @StorageLink('cronchLanguage') language: number = 0;
  @StorageLink('cronchEnter') enterAction: number = 1;
  @State category: number = 0;
  @State page: number = 0;
  private signs: string[][] = [
    ['1','2','3','4','5','6','7','8','9','0'],
    ['@','#','$','%','&','*','(',')','-','/'],
    ['!',';',':','"','?',"'",'=','+','BACK']
  ];
  private bottom: string[] = ['SYMBOLS','LANG',',','SPACE','.','ENTER'];
  label(token: string): string {
    if (token === 'SHIFT') return this.caps ? '⇪' : (this.shifted ? '⬆' : '⇧');
    if (token === 'BACK') return '⌫';
    if (token === 'ENTER') {
      if (this.enterAction === 2) return '→';
      if (this.enterAction === 3) return '⌕';
      if (this.enterAction === 4) return '➤';
      if (this.enterAction === 6) return '✓';
      return '↵';
    }
    if (token === 'LEFT') return '←';
    if (token === 'RIGHT') return '→';
    if (token === 'SPACE') return '＝';
    if (token === 'LANG') return languages[this.language].id;
    if (token === 'SYMBOLS') return this.symbols || this.emoji ? 'abc' : '&123';
    if (token === 'EMOJI') return '☺';
    return this.shifted && !this.symbols ? token.toUpperCase() : token;
  }
  @Builder key(token: string) {
    Button(this.label(token), { type: ButtonType.Normal, stateEffect: true })
      .layoutWeight(keyWeight(token)).height('100%')
      .fontSize(token === 'SPACE' || token === 'SYMBOLS' || token === 'LANG' ? 14 : 21)
      .fontColor(token === 'SPACE' ? '#9DB8D6' : '#FFFFFF')
      .backgroundColor(token === 'SHIFT' && this.shifted ? '#0078D4' :
        (token.length > 1 && token !== 'SPACE' ? '#33475E' : '#1E344D'))
      .borderRadius(0).padding(0).focusable(false)
      .onClick(() => nativeKeyboard.key(token))
  }
  @Builder emojiPicker() {
    Row({space: 2}) {
      Scroll() {
        Row({space: 4}) {
          ForEach(categories, (item: EmojiCategory, idx: number) => {
            Button(item.label).fontSize(12).fontColor('#FFFFFF').backgroundColor(this.category === idx ? '#0078D4' : '#33475E')
              .borderRadius(0).focusable(false).onClick(() => { this.category = idx; this.page = 0; })
          }, (item: EmojiCategory) => item.label)
        }
      }.scrollable(ScrollDirection.Horizontal).layoutWeight(1)
      Button('×').fontSize(18).focusable(false).onClick(() => nativeKeyboard.key('EMOJI'))
    }.height(42)
    Scroll() {
      Flex({wrap: FlexWrap.Wrap}) {
        ForEach(emojiPage(this.category,this.page), (glyph: string) => {
          Button(glyph).width('12.5%').height(42).fontSize(20).focusable(false)
            .borderRadius(0).backgroundColor('#1E344D').onClick(() => nativeKeyboard.emoji(glyph))
        }, (glyph: string) => glyph)
      }
    }.layoutWeight(1)
    Row() {
      Button('Previous').fontSize(12).enabled(this.page > 0).focusable(false).onClick(() => { this.page--; })
      Blank()
      Button('More').fontSize(12).enabled((this.page+1)*48 < categories[this.category].glyphs.length).focusable(false).onClick(() => { this.page++; })
    }.height(36)
  }
  build() {
    Column({ space: 4 }) {
      Row({ space: 4 }) {
        Text('LUMIA REBORN').fontColor('#9DB8D6').fontSize(12)
        Blank()
        Button('←').fontColor('#9DB8D6').fontSize(16).backgroundColor('#000D1A').focusable(false).onClick(() => nativeKeyboard.key('LEFT'))
        Button('→').fontColor('#9DB8D6').fontSize(16).backgroundColor('#000D1A').focusable(false).onClick(() => nativeKeyboard.key('RIGHT'))
        Button('☺').fontColor('#9DB8D6').fontSize(18).backgroundColor('#000D1A').focusable(false).onClick(() => nativeKeyboard.key('EMOJI'))
      }.height(34).width('100%')
      if (this.emoji) { this.emojiPicker() }
      else {
        ForEach(this.symbols ? this.signs : alphabet(this.language), (row: string[], i: number) => {
          Row({ space: 3 }) {
            ForEach(row, (token: string) => { this.key(token) }, (token: string) => token)
          }.padding({ left: i === 1 && row.length === 9 ? 15 : 0, right: i === 1 && row.length === 9 ? 15 : 0 })
          .width('100%').layoutWeight(1)
        }, (_row: string[], i: number) => (this.symbols ? 's' : languages[this.language].id) + i.toString())
        Row({ space: 3 }) {
          ForEach(this.bottom, (token: string) => { this.key(token) }, (token: string) => token)
        }.width('100%').layoutWeight(1)
      }
    }.padding({ left: 3, right: 3, top: 3, bottom: 4 })
    .height('100%').width('100%').backgroundColor('#000D1A')
  }
}
