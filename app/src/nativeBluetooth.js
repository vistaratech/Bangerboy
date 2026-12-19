// Android's own Bluetooth, in the same shape as the browser's navigator.bluetooth, so ble.js can use
// either one. Only the Android app loads this file: its built-in browser has no Web Bluetooth.
import { BleClient, ConnectionPriority } from '@capacitor-community/bluetooth-le';

const tell = (userMessage) => Object.assign(new Error(userMessage), { userMessage });

class Characteristic {
  oncharacteristicvaluechanged = null;

  constructor(...address) {
    this.address = address; // device id, service, characteristic
  }
  startNotifications() {
    return BleClient.startNotifications(...this.address, (value) =>
      this.oncharacteristicvaluechanged?.({ target: { value } }));
  }
  writeValueWithoutResponse(bytes) {
    return BleClient.writeWithoutResponse(...this.address, new DataView(bytes.buffer));
  }
}

class Device extends EventTarget {
  constructor(id) {
    super();
    this.gatt = {
      connect: async () => {
        await BleClient.connect(id, () => this.dispatchEvent(new Event('gattserverdisconnected')));
        // The shortest trigger delay the phone allows. Some phones refuse, and still work.
        await BleClient.requestConnectionPriority(id, ConnectionPriority.CONNECTION_PRIORITY_HIGH).catch(() => {});
        return {
          getPrimaryService: async (service) => ({
            getCharacteristic: async (characteristic) => new Characteristic(id, service, characteristic),
          }),
        };
      },
      disconnect: () => { BleClient.disconnect(id).catch(() => {}); },
    };
  }
}

export const nativeBluetooth = {
  async requestDevice({ filters: [{ services }] }) {
    try {
      await BleClient.initialize({ androidNeverForLocation: true });
    } catch {
      throw tell('Bangerboy may not use Bluetooth yet. Allow "Nearby devices" for it in your phone settings.');
    }
    if (!(await BleClient.isEnabled())) {
      await BleClient.requestEnable().catch(() => { throw tell('Turn on Bluetooth, then connect again.'); });
    }
    try {
      const { deviceId } = await BleClient.requestDevice({ services });
      return new Device(deviceId);
    } catch (err) {
      if (/cancel/i.test(err.message)) throw new DOMException(err.message, 'NotFoundError');
      throw err;
    }
  },
};
