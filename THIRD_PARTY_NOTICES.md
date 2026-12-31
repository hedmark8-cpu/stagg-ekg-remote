# Third-party notices

This Android app's code is written independently in zero-dependency Java. Its understanding of the
Fellow Stagg EKG Pro Wi-Fi HTTP and Bluetooth Low Energy protocols comes from the open-source
projects below, all published under the MIT License. Their copyright notices are reproduced here
as required by the MIT License.

| Project | What it informed | Copyright |
|---|---|---|
| [matthewzammit/stagg-ekg-pro](https://github.com/matthewzammit/stagg-ekg-pro) | Starting protocol reference and safety design | Copyright (c) 2026 Matthew Zammit |
| [bramboe/stagg-ekg-plus-ha](https://github.com/bramboe/stagg-ekg-plus-ha) | `/api` settings record and change mask, firmware generations, and BLE GATT characteristics (`B1`/`B4`/`B5`/`B6`/`B7`) | Copyright (c) 2025 Bram Boersma (bramboe) |
| [fabiankirchen/staggassistant](https://github.com/fabiankirchen/staggassistant) | `/temp` endpoint, console commands, lifted-kettle `nan` handling, and state names | Copyright (c) 2026 Fabian |
| [cermakjn/ha-fellow-stagg-ekg-pro](https://github.com/cermakjn/ha-fellow-stagg-ekg-pro) | Bluetooth characteristics and BLE settings record | Copyright (c) 2025 Levi McCallum |
| [tomtastic/homebridge-stagg-ekg-pro wiki](https://github.com/tomtastic/homebridge-stagg-ekg-pro/wiki) | Firmware analysis of 1.1.76 and 1.2.26, byte meanings, and GATT capture | MIT (tomtastic) |
| [Willmac16/homebridge-kettle](https://github.com/Willmac16/homebridge-kettle) (`ekg-pro-cli` branch) | Kettle console command list and `/cli` usage | MIT (Willmac16) |

Also credited: contributors to the Home Assistant community thread
["BLE reverse engineering a Fellow Stagg EKG Pro kettle"](https://community.home-assistant.io/t/ble-reverse-engineering-a-fellow-stagg-ekg-pro-kettle/863026),
including Murp, Dvvarf, breiflabb, and Willmac16.

## Trademarks

"Fellow", "Stagg", and "EKG" are trademarks of Fellow Industries, Inc. This project is unofficial
and is not affiliated with, endorsed by, or sponsored by Fellow Industries, Inc.

## MIT License

The following license text applies to each project listed above:

> Permission is hereby granted, free of charge, to any person obtaining a copy of this software and
> associated documentation files (the "Software"), to deal in the Software without restriction,
> including without limitation the rights to use, copy, modify, merge, publish, distribute,
> sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is
> furnished to do so, subject to the following conditions:
>
> The above copyright notice and this permission notice shall be included in all copies or
> substantial portions of the Software.
>
> THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT
> NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
> NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM,
> DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT
> OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
