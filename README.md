# AutoLab Eye Test

Experimental A7R II sideload, package `org.openpmca.eyeassist`. Build with `python3 build.py` and install `build/eyeassist-0.1.0.apk` via PMCA. No firmware changes. Untested on hardware.

In Kids & Pets, aim at the eye and hold Centre before touching the shutter. This replaces Why in that goal. Center spot or Center AF means the area setting read back correctly and AF was requested. It does not confirm focus. Release Centre to request the prior area again. Test first without shooting against two objects at different distances.

A second message tests Android one-shot preview delivery independently of AF. Frame received means nonempty bytes arrived, with no validation of image content. No frame means an error or 1.5 second timeout. No images are saved by the probe. Automatic eye recognition and tracking are not implemented.

## Original upstream instructions

# AutoLab

A smarter auto mode for Sony cameras with PlayMemories Camera Apps (PMCA). Say what you are shooting, and AutoLab sets the camera the way a photographer would, then coaches you while you shoot. Installs with [Sony Open PMCA](https://github.com/OpenPMCA/Sony-Open-PMCA).

Package `org.openpmca.autolab` · version 0.1.0 · Android API 10.

![Goals](docs/goals.png)
![Coach](docs/coach.png)

## Goals

| Goal | Mode | Starts at | Slowest shutter | ISO | Focus and drive |
|---|---|---|---|---|---|
| Portrait | Aperture priority | f/2 | 1/125, or twice the handheld limit | up to 6400 | Single, eye focus |
| Kids & Pets | Aperture priority | f/2.8 | 1/500 | up to 12800 | Tracking, burst |
| Sports | Shutter priority | 1/1000 | | up to 12800 | Tracking, fast burst |
| Landscape | Aperture priority | f/8 | handheld limit | up to 1600 | Single |
| Night | Aperture priority | widest | handheld limit | up to 12800 | Single |
| Tripod | Aperture priority | f/8 | 30 s | 100 | Single, 2 s timer |
| Food | Aperture priority | f/4 | 1/60 | up to 6400 | Single, +0.3 EV |

Apertures are clamped to the lens. The handheld limit is 1 / (focal length × crop factor). The slowest shutter is set as the camera's auto ISO minimum shutter speed, so ISO rises before the picture blurs. Bodies without a setting simply skip it.

## Coach

The line at the top is the one thing most worth fixing, in this order:

1. The shutter speed is slower than you can hold steady.
2. Kids or sports: too dark to freeze motion.
3. Highlights are clipping (from the live histogram). Press down.
4. The scene is mostly shadow. Press up.
5. ISO 6400 or above.
6. Portrait: no face found.

Otherwise it says Ready. The coach is rules a photographer would apply, not a trained model: these cameras run Android 2.3 with no room for one.

![Why](docs/why.png)

## Keys

| Key | Goals | Shooting |
|---|---|---|
| Left, right, dials | Choose a goal | Background blur or motion freeze |
| Up, down | | Brighter, darker |
| Centre | Use the goal | Why these settings |
| Shutter | | Focus, shoot |
| MENU | Exit | Back to the goals |

Settings the app changes are put back when it closes.

## Install

```bash
python3 build.py
```

Set the camera to **USB Connection → MTP**, open **Applications** in Sony Open PMCA, choose `build/autolab-0.1.0.apk` and install. Or install AutoLab from the OpenPMCA section of the app list. Start **AutoLab** from the camera's Application List.

## Develop

```bash
./test.sh     # host tests
./render.sh   # screens to build/shots, and the launcher icon
```

`build.py` needs a JDK 17 and Android build-tools plus the API 10 `android.jar`. By default it uses the ones in an [Open-PMCA-Tweak-Framework](https://github.com/OpenPMCA/Open-PMCA-Tweak-Framework) checkout next to this folder; set `ANDROID_BUILD_TOOLS` and `ANDROID_PLATFORM_JAR` otherwise. Sony's classes are reached by reflection, so none are needed to build.

## Credits and licence

MIT, see `LICENSE`. How the Sony camera API behaves was learned from [OpenMemories Framework](https://github.com/ma1co/OpenMemories-Framework) by ma1co and [BetterManual](https://github.com/obs1dium/BetterManual) by obs1dium. No code of theirs is included.

AutoLab is independent and is not affiliated with or endorsed by Sony.
