/** Independent native implementation of the shared .43 layout definitions.
 * Original Android layouts: Logic.kt, Archaeology.kt, KeyboardView.kt. */
export type ActionKind = 'insert' | 'backspace' | 'enter' | 'left' | 'right' | 'none';
export class KeyAction {
  kind: ActionKind;
  text: string;
  constructor(kind: ActionKind, text: string = '') { this.kind = kind; this.text = text; }
}
export class LanguageLayout {
  id: string;
  rows: string[];
  constructor(id: string, rows: string[]) { this.id = id; this.rows = rows; }
}
export const languages: LanguageLayout[] = [
  new LanguageLayout('ENG',['qwertyuiop','asdfghjkl','zxcvbnm']),
  new LanguageLayout('DEU',['qwertzuiopü','asdfghjklöä','yxcvbnmß']),
  new LanguageLayout('РУС',['йцукенгшщзхъ','фывапролджэ','ячсмитьбю']),
  new LanguageLayout('ESP',['qwertyuiop','asdfghjklñ','zxcvbnm']),
  new LanguageLayout('FRA',['azertyuiop','qsdfghjklm',"wxcvbn'"]),
  new LanguageLayout('POR',['qwertyuiop','asdfghjklç','zxcvbnm']),
  new LanguageLayout('ITA',['qwertyuiop','asdfghjkl','zxcvbnm']),
  new LanguageLayout('NLD',['qwertyuiop','asdfghjkl','zxcvbnm']),
  new LanguageLayout('SWE',['qwertyuiop','asdfghjklö','zxcvbnm']),
  new LanguageLayout('TUR',['qwertyuiop','asdfghjklş','zxcvbnm']),
  new LanguageLayout('POL',['qwertyuiop','asdfghjkl','zxcvbnm']),
  new LanguageLayout('IND',['qwertyuiop','asdfghjkl','zxcvbnm'])
];
export function alphabet(index: number): string[][] {
  const lang = languages[index] || languages[0];
  return [lang.rows[0].split(''),lang.rows[1].split(''),['SHIFT',...lang.rows[2].split(''),'BACK']];
}
export function keyWeight(token: string): number {
  if (token === 'SPACE') return 4.5;
  if (token === 'SHIFT' || token === 'BACK' || token === 'ENTER' || token === 'SYMBOLS') return 1.5;
  if (token === ',' || token === '.' || token === '.com') return token === '.com' ? 1.5 : 0.75;
  return 1;
}
export function panelHeight(width: number, height: number, density: number): number {
  if (!(width > 0 && height > 0 && density > 0)) return 0;
  return Math.round(Math.min(height * (width > height ? 0.48 : 0.44), (width > height ? 230 : 310) * density));
}
export class KeyboardState {
  shift: boolean = false;
  caps: boolean = false;
  symbols: boolean = false;
  emoji: boolean = false;
  language: number = 0;
  enterAction: number = 1;
  private lastShift: number = 0;
  reset(): void { this.shift = false; this.caps = false; this.symbols = false; this.emoji = false; this.enterAction = 1; this.lastShift = 0; }
  key(token: string, now: number = Date.now()): KeyAction {
    if (token === 'SHIFT') {
      if (this.caps) { this.caps = false; this.shift = false; }
      else if (this.shift && now - this.lastShift >= 0 && now - this.lastShift <= 350) { this.caps = true; }
      else { this.shift = !this.shift; }
      this.lastShift = now; return new KeyAction('none');
    }
    if (token === 'SYMBOLS') { this.symbols = !this.symbols; this.emoji = false; this.shift = false; this.caps = false; return new KeyAction('none'); }
    if (token === 'EMOJI') { this.emoji = !this.emoji; this.symbols = false; return new KeyAction('none'); }
    if (token === 'LANG') { this.language = (this.language + 1) % languages.length; this.shift = false; this.caps = false; return new KeyAction('none'); }
    if (token === 'BACK') return new KeyAction('backspace');
    if (token === 'ENTER') return new KeyAction('enter');
    if (token === 'LEFT') return new KeyAction('left');
    if (token === 'RIGHT') return new KeyAction('right');
    if (token === 'SPACE') return new KeyAction('insert',' ');
    if (token === '.com') return new KeyAction('insert',token);
    if (token.length !== 1) return new KeyAction('none');
    const value: string = (this.shift || this.caps) && !this.symbols ? token.toUpperCase() : token;
    this.shift = this.caps;
    return new KeyAction('insert',value);
  }
}
