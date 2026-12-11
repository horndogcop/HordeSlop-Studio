# HordeSlop Studio

> **AI Notice ("Vibeslopped")**: All code and writing in this app are 100% **vibeslopped** by AI:
> - `models/gemini-4-hydrogen`, `Gemini 3.5 flash lite`, `Gemini flash latest` via Google AI Studio
> - Grok (via grok.com)
> - Claude (via duck.ai)

    - *Human-written notes are in italics. They are mostly corrections*

HordeSlop Studio is a feature-packed Android app for creating AI images through [AI Horde](https://aihorde.net), a free, crowd-sourced network of ~~Stable Diffusion and Flux~~ workers provided by volunteers worldwide.
    - *we have more than that, but we also have text workers*

You don't need a high-end graphics card, a subscription, or an account to get started. Just type an idea and generate images right on your phone or tablet.

---

## Getting Started

1. **Open the app**: You start in anonymous mode immediately—no registration, ~`credit card~~, or setup required.
    - *technically true, you don't need a credit card. but you also don't need a credit card to use horde at all.*
3. **Type your prompt**: Describe whatever you want to see (e.g., `"an astronaut walking through a neon rainforest at twilight"`).
4. **Tap Generate**: Your request is sent to the volunteer network, and your image will download automatically when completed.
5. *(Optional)* **Add an API key**: If you have an AI Horde account, paste your API key in **Settings** to use priority kudos and check your account stats.
    - *Highly recommended. Just having an account gets you higher priority.*

---

## Features

### 🎨 The Creation Studio
- **Prompts & Negative Prompts**: Describe what you want to see, and specify what you want to avoid (like `"blurry"` or `"deformed"`).
    - *no shit. thanks for describing the most basic functionality, Gemini*
- **Template Starter Prompts**: Tap the prompt chips to load creative starting prompts or randomize ideas when you need inspiration.
    - *I do believe I've got hundreds by now.*
- **Prompt History & Favorites**: Easily look back at your past prompt ideas, search your history, and star your favorites for quick reuse.
    - *This needs work, currently it restores all your settings, not just the prompt. if you wanted to do that, you'd do it from the gallery. I'm also not sure it's not using a second database of generations for this...*
- **Fullscreen Prompt Editor**: Expand the text box into an uncluttered fullscreen view to write detailed descriptions comfortably.
- **Import from Web & Apps**: Paste generation links from **aihorde.net**, **ArtBot**, or **StableUI** (or tap shared links from other apps) to instantly load all generation settings into Studio.

### 🤖 Models & Community Styles
- **Browse Active Models**: View all live AI Horde models (SD 1.5, SDXL, Flux, Pony, Illustrious, and more) with real-time worker counts, queue depth, estimated wait times, and sample previews.
    - *Also supported: pseudo-models where the app itself picks a model based on a baseline. This is a feature I've wanted for Horde, as it allows you to use sane settings and not receive a pony model with clip skip 1 at 512x512...*
- **Multi-Model Generations**: Send your prompt to multiple models at the same time to compare how different AI models interpret your idea, or let the app randomly pick one.
- **Saved Model Defaults**: Save custom settings (resolution, steps, CFG, samplers) tailored to each specific model.
- **Community Styles**: Browse hundreds of community art styles~~ and lighting presets~~. Filter by category, search by name, view style preview thumbnails, star your favorites, or apply multiple styles~~ together~~. Features a compact header with inline search and category filter chips, plus HTTP ETag caching for fast, bandwidth-efficient catalog loading.
    - *hundreds? lol. multiple styles sends multiple requests, not a single request. Only styles with overridable settings allow them to be overridden.*
- **Automatic Style Sizing**: Styles can automatically set the recommended aspect ratio and resolution, with the option to lock or override dimensions manually.

### ⚡ Fine-Tuned Controls
- **Aspect Ratios & Megapixels**: Pick standard ratios (Square 1:1, Portrait 9:16 or 4:3, Landscape 16:9 or 3:4, Ultrawide 21:9) and image quality presets (0.25 MP up to 1.5 MP). The app automatically snaps dimensions to 64-pixel boundaries for optimal generation, with responsive modal sizing and tablet max-width constraints.
    - *I intend to add aspect ratio locking and size changing like ArtBot has*
- **Sampling & Guidance**: Fine-tune your generation steps, CFG scale (prompt adherence), Clip Skip, and choose from recommended and advanced samplers and schedulers (including Karras, SGM Uniform, and more).
- **Batch Generations**: Generate batches of 1 to 20 images in a single tap.
- **High-Resolution Fix (Hires Fix)**: Enhance fine details and prevent common composition artifacts when creating higher resolution images.
- ~~**Face Fixers & Post-Processing**: Apply face restoration (GFPGAN) and upscalers (RealESRGAN) to polish final portraits and artwork.~~
    - *I don't think this is exposed yet.*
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
- **Background Downloads**: Switch to other apps while your images generate; the background collector service automatically checks the server and alerts you when your artwork is ready (with runtime notification permissions on Android 13+ and Android 12+ execution guards).
- **Queue Controls**: Cancel active or pending jobs, pause downloads, and dismiss finished requests. In-flight jobs cancelled during asynchronous submission are immediately cancelled on the server to prevent orphaned generations.
    - *You can also pause the queue, in order to generate from elsewhere. I won't stop you from queueing up 1000 generations in the app. Planned: set max concurrency used by the app, to allow using multiple at once. Need to investigate bringing in outside generations first.*
- **One-Tap Retry & Resubmit**: Resubmit failed requests with the same seed or a new seed in one tap.

### 🖼️ Built-In Gallery & Fullscreen Viewer
- **Customizable Layout**: Browse your saved creations in a responsive grid (1 to 6 columns) or a chronological paged list.
- **Search & Filters**: Quickly filter your gallery by completed images, in-progress jobs, or failed requests, or search directly by prompt text or model name.
- **Fullscreen Viewer**: Swipe smoothly through your creations with high-resolution viewing and zoom, with safe page clamping to prevent viewer resets or wedging when deleting items.
- **Send Back to Studio**: Load any past generation's exact prompt, negative prompt, model, style, LoRAs, and parameters back into the Studio with a single tap.
- **Reroll on the Fly**: Generate an instant variation of any saved image with a fresh seed.
- **Human-Readable Metadata**:
  - Inspect embedded image metadata natively across **WebP**, **PNG**, and **JPEG** formats (including EXIF, XMP, ComfyUI, Automatic1111, and AI Horde parameters) with 64-bit bounds validation offloaded to background threads.
    - *Native container parsing supports WebP, PNG, and JPEG.*
  - Clean, organized parameters view showing the exact style, LoRAs, dimensions, steps, samplers, and server flags used—formatted in plain language instead of raw code.
  - Parameters remain collapsed by default so you can read the prompt first and expand details when you want them.
  - Copy a tidy text summary of the generation parameters to your clipboard, or export full parameters JSON asynchronously with in-app banner feedback.
- **External Image Inspector**: Open any image from your device storage or other apps to inspect its embedded generation metadata, add it to your gallery, or load its settings into Studio.

### 📤 Sharing & Device Integration
- **Privacy-First Sharing**: Share images directly to social media or messaging apps, with the option to keep or strip hidden metadata. Set your preference to always strip, always keep, or ask each time.
- **Clipboard Support**: Copy images or generation summaries straight to your system clipboard for easy pasting into other apps.
- **Share Parameters as Web Links**: Generate shareable web links formatted for **aihorde.net**, **ArtBot**, or **StableUI** so friends can replicate your creations in their browser.
- **Associate the app as a consumer of URLs for the above services**
    - *__Not recommended__. must be enabled manually in settings. I personally intentionally don't have a default browser set so I can open links in whatever app/browser I want. I **highly** recommend you don't do this.*
- **Set as Wallpaper**: Set your favorite generated artwork as your phone or tablet's Home Screen, Lock Screen, or both.
    - *Tested with wallpaper picker activity alias and ACTION_SET_WALLPAPER intent routing.*
- **External Storage Management**: Save images in private app storage or export them to your public Pictures/Downloads directory.

### ⚙️ Personalization & Settings
- **Flexible Navigation**: Choose between a Bottom Navigation Bar, a Navigation Rail (optimized for tablets, foldables, and landscape screens), or ~~Top Tabs~~ *menu*.
- **Floating or Docked Generate Button**: Position the Generate button right inside the queue, in the bottom bar, or as a floating action button.
- **Custom App Icons**: Personalize your home screen with a selection of app icons, including the Haidra logo, Retro Robot, and classic themes.
    - *There are no classic themes. there are no **themes** at all, there's are icons. The robot is default. I added the Haidra logo because it's less generic and the original idea for this app was just a webview wrapper for aihorde.net. A real icon is planned.*
- **Memory for Sections**: The app remembers which cards and toolbars you prefer expanded or collapsed across app restarts.
- **Private Gallery Mode**: Enable `.nomedia` indexing prevention to keep your generated images private from third-party photo gallery apps.
- **Custom Storage Folders**: Use Android's Storage Access Framework (SAF) to save images directly to your preferred folder or SD card. *Defaults to __Download/HordeSlop Studio__. Also allows using internal app storage, which is **not** recommended, as it gets wiped when you uninstall*
- **Custom Style Lists & Endpoints**: Add custom style repository URLs or connect to alternate AI Horde server endpoints. In-memory settings synchronize atomically with network rate limiters and catalog refreshers.
    - *I don't expect anyone to care about this. I do.*
- **Backup & Restore**: Export your full history, favorites, model defaults, and settings to a JSON file and restore them whenever you change devices.
    - *API keys are stored in a dedicated credential store excluded from Android Cloud Backups and device transfers, with an explicit security warning when exporting JSON backups containing credentials. Everything else should restore (not fully tested), but no images will be visible in gallery. I'm not sure if it's even possible to fix this without first requesting the user provide access to the directory first and reading embedded metadata for the images inside.*

---

## Notes & Legal

- Dual-licensed under [Apache-2.0](LICENSE) or [The Unlicense](https://unlicense.org).
- For developer documentation, architecture guides, and build instructions, see [DEVELOPMENT.md](DEVELOPMENT.md).
- Issues and feature tracking are maintained on the [GitHub project roadmap](https://github.com/users/horndogcop/projects/1).
