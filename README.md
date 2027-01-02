[![Android CI Build](https://github.com/horndogcop/HordeSlop-Studio/actions/workflows/android-build.yml/badge.svg)](https://github.com/horndogcop/HordeSlop-Studio/actions/workflows/android-build.yml)

# HordeSlop Studio

> **AI Notice ("Vibeslopped")**: All code and writing in this app are 100% **vibeslopped** by AI:
> - `models/gemini-4-hydrogen`, `Gemini 3.5 flash lite`, `Gemini flash latest` via Google AI Studio *(and occasionally Google search AI mode)*
> - Grok (via grok.com)
> - Claude (via duck.ai)
> - *Human-written notes are in italics. They are mostly corrections*

HordeSlop Studio is a feature-packed Android app for creating AI images through [AI Horde](https://aihorde.net), a free, crowd-sourced network of ~~Stable Diffusion and Flux~~ workers provided by volunteers worldwide.
    - *we have more than that, but we also have text workers*

You don't need a high-end graphics card, a subscription, or an account to get started. Just type an idea and generate images right on your phone or tablet.

---

## Install & Automatic Updates (F-Droid)

You can download APKs directly from [GitHub Releases](https://github.com/horndogcop/HordeSlop-Studio/releases), or add one of the official F-Droid repositories in **F-Droid**, **Droid-ify**, **Neo Store**, or **Obtainium** to receive automatic updates:

- **Release channel (`net.hordeslop.studio`)**: `https://horndogcop.github.io/HordeSlop-Studio/fdroid/repo`
- **Debug / Main CI channel (`net.hordeslop.studio.debug`)**: `https://horndogcop.github.io/HordeSlop-Studio/fdroid-debug/repo` *(installs side-by-side with the release app)*

To add a repository:
1. Open the [HordeSlop Studio project page](https://horndogcop.github.io/HordeSlop-Studio/) and tap **Add to F-Droid / Droid-ify** under your chosen channel (or copy the repository URL and SHA-256 signing fingerprint shown there).
2. Confirm the matching SHA-256 fingerprint in your client when prompted.
3. Install HordeSlop Studio from the repository to get in-place updates for new builds.

---

## Getting Started

1. **Open the app**: You start in anonymous mode immediately—no registration, ~~credit card~~, or setup required.
    - *technically true, you don't need a credit card. but you also don't need a credit card to use horde at all.*
3. **Type your prompt**: Describe whatever you want to see (e.g., `"an astronaut walking through a neon rainforest at twilight"`).
4. **Tap Generate**: Your request is sent to the volunteer network, and your image will download automatically when completed.
5. *(Optional)* **Add an API key**: If you have an AI Horde account, paste your API key in **Settings** to use priority kudos and check your account stats.
    - *Highly recommended. Just having an account gets you higher priority.*

---

## Features

### 🎨 The Creation Studio
- **Prompts & Negative Prompts**: Describe what you want to see, and specify what you want to avoid (like `"blurry"` or `"deformed"`).
    - *no shit. but please don't neg deformed, models that actually know what that means won't give it to you anyways...*
- **Template Starter Prompts**: Tap the prompt chips to load creative starting prompts or randomize ideas when you need inspiration.
    - *I do believe I've got hundreds by now.*
- **Prompt History & Favorites**: Easily look back at your past prompt ideas, search your history, and star your favorites for quick reuse.
    - *This needs work, currently it ~~restores all your settings, not just the prompt. if you wanted to do that, you'd do it from the gallery. I'm also not sure it's not using a second database of generations for this...~~ stores duplicate entries. a multi-level deduplication is planned to group similar prompts together (using jaccard for tags and NLP or something for natural language)*
- **Fullscreen Prompt Editor**: Expand the text box into an uncluttered fullscreen view to write detailed descriptions comfortably.
- **Import from Web & Apps**: Paste generation links from **aihorde.net**, **ArtBot**, or **StableUI** (or tap shared links from other apps) to instantly load all generation settings into Studio.

### 🤖 Models & Community Styles
- **Browse Active Models**: View all live AI Horde models (SD 1.5, SDXL, Flux, Pony, Illustrious, and more) with real-time worker counts, queue depth, estimated wait times, and sample previews.
    - *Also supported: pseudo-models where the app itself picks a model based on a baseline. This is a feature I've wanted for Horde, as it allows you to use sane settings and not receive a pony model with clip skip 1 at 512x512...*
- **Multi-Model Generations**: Send your prompt to multiple models at the same time to compare how different AI models interpret your idea, or let the app randomly pick one.
- **Saved Model Defaults**: Save custom settings (resolution, steps, CFG, samplers) tailored to each specific model.
- **Community Styles**: Browse community art styles. Filter by category, search by name, view style preview thumbnails, star your favorites, or apply styles to your prompt.
    - *multiple styles sends multiple requests, not a single request. Only styles with overridable settings allow them to be overridden.*
- **Automatic Style Sizing**: Styles can automatically set the recommended aspect ratio and resolution, with the option to lock or override dimensions manually.

### ⚡ Fine-Tuned Controls
- **Aspect Ratios & Megapixels**: Pick standard ratios (Square 1:1, Portrait 9:16 or 4:3, Landscape 16:9 or 3:4, Ultrawide 21:9) and image quality presets (0.25 MP up to 1.5 MP).
- **Sampling & Guidance**: Fine-tune your generation steps, CFG scale (prompt adherence), Clip Skip, and choose from recommended and advanced samplers and schedulers (including Karras, SGM Uniform, and more).
- **Batch Generations**: Generate batches of 1 to 20 images in a single tap.
- **High-Resolution Fix (Hires Fix)**: Enhance fine details and prevent common composition artifacts when creating higher resolution images.
- **Face Fixers & Post-Processing**: Apply face restoration and upscalers to polish final portraits and artwork.
- ~~**Tiling**: Create seamless, repeating patterns and textures.~~
    - *This is definitely not exposed yet*
- **Seed Control**: Re-use an exact seed to recreate a previous composition or randomize it for fresh variations every time.

### 🎭 LoRAs & Embeddings (Civitai Integration)
- **Built-in Civitai Browser**: Search thousands of community LoRAs and Textual Inversions (TIs / embeddings) directly inside the app.
- **Safety & Content Filters**: Toggle SFW and mature content filters with clean preview cards, version selectors, and detailed resource descriptions.
- **Independent Model & CLIP Weights**: Adjust the influence of each LoRA on your image and prompt separately.
- **Smart Triggers**: ~~Automatically~~ inject official trigger words into your positive prompt, negative prompt, or let the Horde server handle trigger injection automatically.
    - *it's not automatic*
- **Stack & Reorder**: Attach up to 5 LoRAs and 5 embeddings at once and drag to reorder their priority.

### 📋 Live Generation Queue
- **Real-Time Progress**: Watch queue position, active worker names, estimated wait time, elapsed time, and kudos usage as images generate.
    - *Not sure if it's really real-time or not. there's some info in the gallery page on pending generations if you change the filter to include all. TBD: retry failures. I think they disappear into nowhere...*
- **Background Downloads**: Switch to other apps while your images generate; the background collector service automatically checks the server and alerts you when your artwork is ready.
- **Queue Controls**: Cancel active or pending jobs, pause downloads, and dismiss finished requests.
    - *You can also pause the queue, in order to generate from elsewhere. I won't stop you from queueing up 1000 generations in the app. Planned: set max concurrency used by the app, to allow using multiple at once. Need to investigate bringing in outside generations first.*
- **One-Tap Retry & Resubmit**: Resubmit failed requests with the same seed or a new seed in one tap.

### 🖼️ Built-In Gallery & Fullscreen Viewer
- **Customizable Layout**: Browse your saved creations in a responsive grid (1 to 6 columns) or a chronological paged list.
- **Search & Filters**: Quickly filter your gallery by completed images, in-progress jobs, or failed requests, or search directly by prompt text or model name.
- **Fullscreen Viewer**: Swipe smoothly through your creations with high-resolution viewing and zoom.
- **Send Back to Studio**: Load any past generation's exact prompt, negative prompt, model, style, LoRAs, and parameters back into the Studio with a single tap.
- **Reroll on the Fly**: Generate an instant variation of any saved image with a fresh seed.
- **Human-Readable Metadata**:
  - Inspect embedded image metadata from **WebP**, **PNG**, and **JPEG** images (including EXIF, AI Horde parameters, Automatic1111, and ComfyUI workflows).
    - *Native WebP format is fully supported. Reading metadata from complex third-party PNG/JPEG formats or custom ComfyUI node graphs is beta functionality and might not always extract every parameter.*
  - Clean, organized parameters view showing the exact style, LoRAs, dimensions, steps, samplers, and server flags used—formatted in plain language instead of raw code.
  - Parameters remain collapsed by default so you can read the prompt first and expand details when you want them.
  - Copy a tidy text summary of the generation parameters to your clipboard, or export full parameters as a JSON file.
- **External Image Inspector**: Open any image from your device storage or other apps to inspect its embedded generation metadata, add it to your gallery, or load its settings into Studio.

### 📤 Sharing & Device Integration
- **Privacy-First Sharing**: Share images directly to social media or messaging apps, with the option to keep or strip hidden metadata. Set your preference to always strip, always keep, or ask each time.
- **Clipboard Support**: Copy images or generation summaries straight to your system clipboard for easy pasting into other apps.
- **Share Parameters as Web Links**: Generate shareable web links formatted for **aihorde.net**, **ArtBot**, or **StableUI** so friends can replicate your creations in their browser.
- **Associate the app as a consumer of URLs for the above services**
    - *__Not recommended__. must be enabled manually in settings. I personally intentionally don't have a default browser set so I can open links in whatever app/browser I want. I **highly** recommend you don't do this.*
- **Set as Wallpaper**: Set your favorite generated artwork as your phone or tablet's Home Screen, Lock Screen, or both.
    - *(Beta functionality: direct wallpaper setting depends on your device launcher and Android version, or you can use your system wallpaper picker).*
- **External Storage Management**: Save images in internal or removable SD/USB app storage, public Downloads, or custom/cloud SAF folders (including rclone SAF apps such as Round Sync or RSAF).

### ⚙️ Personalization & Settings
- **Flexible Navigation**: Choose between a Bottom Navigation Bar, a Navigation Rail (optimized for tablets, foldables, and landscape screens), or ~~Top Tabs~~ *menu*.
- **Floating or Docked Generate Button**: Position the Generate button right inside the queue, in the bottom bar, or as a floating action button.
- **Custom App Icons**: Personalize your home screen with a selection of app icons, including the Slime Pencil (default), Haidra logo, and Classic Robot.
    - *There are no classic themes. there are no **themes** at all, there are icons. I added the Haidra icon because I like it, and to have something better than the default android robot. There is now a default icon and multiple alternatives.
- **Custom Style Lists & Endpoints**: Add custom style repository URLs or connect to alternate AI Horde server endpoints.
    - *I don't expect anyone to care about this. I do.*
- **Backup & Restore**: Export your full history, favorites, model defaults, and settings to a JSON file and restore them whenever you change devices.
    - *Settings and history restore cleanly, but image files must be present on your device storage to appear in the gallery.*

---

## Notes & Legal

- Dual-licensed under [Apache-2.0](LICENSE) or [The Unlicense](https://unlicense.org).
- For developer documentation, architecture guides, and build instructions, see [DEVELOPMENT.md](DEVELOPMENT.md).
- Issues and feature tracking are maintained on the [GitHub project roadmap](https://github.com/users/horndogcop/projects/1).
