import { InputMethodExtensionAbility } from '@kit.IMEKit';
import { Want } from '@kit.AbilityKit';
import { nativeKeyboard } from './NativeKeyboard';

export default class Service extends InputMethodExtensionAbility {
  onCreate(_want: Want): void { nativeKeyboard.start(this.context); }
  onDestroy(): void { nativeKeyboard.stop(); }
}
