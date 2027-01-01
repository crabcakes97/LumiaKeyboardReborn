import { inputMethodEngine } from '@kit.IMEKit';
import { InputMethodExtensionContext } from '@kit.IMEKit';
import { display } from '@kit.ArkUI';
import { SessionQueue, EditorSink } from '../core/SessionQueue';
import { KeyboardState, KeyAction, panelHeight } from '../core/KeyboardState';

class NativeEditor implements EditorSink {
  private client: inputMethodEngine.InputClient;
  action: number = 1;
  constructor(client: inputMethodEngine.InputClient) { this.client = client; }
  insert(text: string): Promise<boolean> { return this.client.insertText(text); }
  backspace(): Promise<boolean> { return this.client.deleteForward(1); }
  enter(): Promise<boolean> { return this.client.sendKeyFunction(this.action); }
  async left(): Promise<boolean> {
    await this.client.moveCursor(inputMethodEngine.Direction.CURSOR_LEFT); return true;
  }
  async right(): Promise<boolean> {
    await this.client.moveCursor(inputMethodEngine.Direction.CURSOR_RIGHT); return true;
  }
}

export class NativeKeyboard {
  private queue: SessionQueue = new SessionQueue();
  private state: KeyboardState = new KeyboardState();
  private panel: inputMethodEngine.Panel | undefined = undefined;
  private ability: inputMethodEngine.InputMethodAbility | undefined = undefined;
  private visible: boolean = false;
  private alive: boolean = false;
  private bound: boolean = false;
  private generation: number = 0;
  private lifetime: number = 0;
  private editorEpoch: number = 0;
  private displayChanged: (_id: number) => void = (_id: number) => { this.renderPanel(); };
  private panelWork: Promise<void> = Promise.resolve();
  private syncState(): void {
    AppStorage.setOrCreate('cronchShift', this.state.shift);
    AppStorage.setOrCreate('cronchSymbols', this.state.symbols);
    AppStorage.setOrCreate('cronchEmoji', this.state.emoji);
    AppStorage.setOrCreate('cronchLanguage', this.state.language);
    AppStorage.setOrCreate('cronchEnter', this.state.enterAction);
    AppStorage.setOrCreate('cronchCaps', this.state.caps);
  }
  key(token: string): void {
    if (!this.alive || !this.visible || !this.bound) return;
    const action: KeyAction = this.state.key(token);
    this.syncState();
    if (action.kind === 'insert') this.queue.enqueue((sink: EditorSink) => sink.insert(action.text));
    else if (action.kind === 'backspace') this.queue.enqueue((sink: EditorSink) => sink.backspace());
    else if (action.kind === 'enter') this.queue.enqueue((sink: EditorSink) => sink.enter());
    else if (action.kind === 'left') this.queue.enqueue((sink: EditorSink) => sink.left());
    else if (action.kind === 'right') this.queue.enqueue((sink: EditorSink) => sink.right());
  }
  emoji(glyph: string): void {
    if (!this.alive || !this.visible || !this.bound || !this.state.emoji || !glyph || glyph.length > 64) return;
    this.queue.enqueue((sink: EditorSink) => sink.insert(glyph));
  }
  private renderPanel(): void {
    const next: number = ++this.generation;
    this.panelWork = this.panelWork.then(async () => {
      const panel = this.panel;
      if (!this.alive || !panel || next !== this.generation) return;
      try {
        if (this.visible && this.bound) {
          const screen = display.getDefaultDisplaySync();
          const h: number = panelHeight(screen.width,screen.height,screen.densityPixels);
          await panel.resize(screen.width, h);
          if (next !== this.generation || !this.alive) return;
          await panel.moveTo(0, screen.height - h);
          if (next !== this.generation || !this.alive) return;
          await panel.show();
        } else {
          await panel.hide();
        }
      } catch (_) { /* no editor text retained or logged */ }
    });
  }
  start(context: InputMethodExtensionContext): void {
    this.alive = true;
    const lifetime: number = ++this.lifetime;
    try { display.on('change', this.displayChanged); } catch (_) {}
    this.state.reset(); this.syncState();
    const ability: inputMethodEngine.InputMethodAbility = inputMethodEngine.getInputMethodAbility();
    this.ability = ability;
    ability.on('inputStart', (_controller: inputMethodEngine.KeyboardController, client: inputMethodEngine.InputClient) => {
      if (!this.alive) return;
      this.bound = true;
      const epoch = ++this.editorEpoch;
      const editor = new NativeEditor(client);
      this.queue.bind(editor);
      client.getEditorAttribute().then((attr: inputMethodEngine.EditorAttribute) => {
        if (!this.alive || !this.bound || epoch !== this.editorEpoch) return;
        const action = attr.enterKeyType;
        if (action >= 1 && action <= 7) { editor.action = action; this.state.enterAction = action; this.syncState(); }
      }).catch(() => {});
      this.queue.setVisible(this.visible);
      this.state.reset(); this.syncState();
      this.renderPanel();
    });
    ability.on('inputStop', () => {
      this.editorEpoch++; this.bound = false; this.visible = false;
      this.queue.unbind(); this.state.reset(); this.syncState(); this.renderPanel();
    });
    ability.on('keyboardShow', () => {
      if (!this.alive) return;
      this.visible = true; this.queue.setVisible(true); this.renderPanel();
    });
    ability.on('keyboardHide', () => {
      this.visible = false; this.queue.setVisible(false);
      this.state.reset(); this.syncState(); this.renderPanel();
    });
    const info: inputMethodEngine.PanelInfo = {
      type: inputMethodEngine.PanelType.SOFT_KEYBOARD,
      flag: inputMethodEngine.PanelFlag.FLG_FIXED
    };
    // One fixed panel per ability, created once from the documented lifecycle entry.
    ability.createPanel(context, info).then(async (panel: inputMethodEngine.Panel) => {
      if (!this.alive || lifetime !== this.lifetime) { await ability.destroyPanel(panel); return; }
      try { await panel.setUiContent('pages/LumiaKeyboard'); } catch (_) { await ability.destroyPanel(panel); return; }
      if (!this.alive || lifetime !== this.lifetime) { await ability.destroyPanel(panel); return; }
      this.panel = panel; this.renderPanel();
    }).catch(() => { /* native SDK/device diagnostics required; no text logs */ });
  }
  stop(): void {
    this.alive = false; this.lifetime++;
    try { display.off('change', this.displayChanged); } catch (_) {}
    this.editorEpoch++; this.bound = false; this.visible = false; this.generation++;
    this.queue.unbind(); this.state.reset(); this.syncState();
    const ability = this.ability;
    const panel = this.panel;
    if (ability) {
      ability.off('inputStart'); ability.off('inputStop');
      ability.off('keyboardShow'); ability.off('keyboardHide');
      if (panel) ability.destroyPanel(panel).catch(() => {});
    }
    this.panel = undefined; this.ability = undefined;
  }
}

export const nativeKeyboard: NativeKeyboard = new NativeKeyboard();
