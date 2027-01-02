<p align="center">
  <a href="https://0lucid0.github.io/BuildPali/"><img src="docs/assets/images/lang-ko.svg" height="60" alt="한국어 문서"></a>
  &nbsp;
  <a href="https://0lucid0.github.io/BuildPali/en/"><img src="docs/assets/images/lang-en-on.svg" height="60" alt="English docs"></a>
</p>

<p align="center"><a href="README.md">이 글을 한국어로 보기</a></p>

# BuildPali

A Minecraft mod for building big and fast. Build with the mouse in an in-game editor or with `/bp` commands: both do the same thing.

**[Get started in 5 minutes](https://0lucid0.github.io/BuildPali/en/guides/GETTING_STARTED/)** · [User guide](https://0lucid0.github.io/BuildPali/en/) · [Find a command by what you want to do](https://0lucid0.github.io/BuildPali/en/reference/COMMANDS/)

![The editor: a selected building with move and rotate handles, tools on the left, world settings on the right](docs/assets/images/shot-editor-hero.png)

> **Not released yet.** There is no file to download so far. To try it now, [build it yourself](#build-it-yourself).

## What you can do

| | |
|---|---|
| ![Two towers that get lighter towards the top, and a weathered wall](docs/assets/images/shot-edit-patterns.png)<br>**Paint walls and towers with mixed blocks**<br>By ratio, gradient or noise | ![A ring, a pyramid, a cone, a dome and a round maze](docs/assets/images/shot-generate-shapes.png)<br>**Make shapes and mazes**<br>Just choose the size and the blocks |
| ![A hill planted with flowers and trees](docs/assets/images/shot-near-sculpt.png)<br>**Shape and decorate the land**<br>Raise hills, then add grass, flowers and trees | ![A copied building pasted next to the original, turned](docs/assets/images/shot-clipboard-paste.png)<br>**Copy, turn and paste**<br>Save and load schematic files too |

- **Mistakes are fine.** `Ctrl+Z` or `/bp history undo` takes an edit back, and you can undo only inside a selection.
- **No need to memorise commands.** Search with `Ctrl+P` in the editor, or type `/bp` in chat and press `Tab`.
- **`//set` and `//copy` from WorldEdit work as they are.** [Coming from WorldEdit or Axiom](https://0lucid0.github.io/BuildPali/en/guides/MIGRATION_GUIDE/)

## Your first edit

Do this in creative mode.

**In the editor:** press `Right Shift`, draw a box with the selection tool on the left, pick a block, and press fill in the bar at the bottom.

**With commands:** left-click one corner and right-click the other with the wooden axe, then fill.

```
/bp tool give selection
/bp edit set stone_bricks,mossy_stone_bricks
/bp history undo
```

## What you need

- Minecraft **1.21.1** with [Fabric Loader](https://fabricmc.net/use/) and [Fabric API](https://modrinth.com/mod/fabric-api)
- BuildPali's `core` file, and `gui` as well if you want the editor

| File | What it does | |
|---|---|---|
| `core` | Selecting, editing, shapes, brushes, copying, undo | Required |
| `gui` | The editor | Recommended |
| `3dio` | `.schem`, `.schematic` and `.litematic` files | Optional |
| `terrain` | Terrain generation and terrain brushes | Optional |
| `ai` | A building assistant you talk to (in preparation) | Optional |

**On a server**, `core` alone is enough for commands, even for players without the mod. To open the editor, each player adds `core` and `gui` to their own game. Permissions and limits are in the [server guide](https://0lucid0.github.io/BuildPali/en/guides/SERVER_ADMIN_GUIDE/).

## Learn more

| You want to know | Guide |
|---|---|
| The editor and its shortcuts | [Editor guide](https://0lucid0.github.io/BuildPali/en/guides/EDITOR_GUI_GUIDE/) |
| Selecting and filling | [Selection](https://0lucid0.github.io/BuildPali/en/guides/SELECTION_GUIDE/) · [Editing](https://0lucid0.github.io/BuildPali/en/guides/EDIT_GUIDE/) |
| Brushes and shapes | [Brushes](https://0lucid0.github.io/BuildPali/en/guides/BRUSH_GUIDE/) · [Shapes and mazes](https://0lucid0.github.io/BuildPali/en/guides/GENERATE_GUIDE/) |
| Mixing blocks, and choosing which ones change | [Patterns](https://0lucid0.github.io/BuildPali/en/reference/PATTERNS_REFERENCE/) · [Masks](https://0lucid0.github.io/BuildPali/en/reference/MASKS_REFERENCE/) |
| Answers when you are stuck | [FAQ](https://0lucid0.github.io/BuildPali/en/reference/FAQ/) |

Found a bug, or missing something? Tell us in the [issues](https://github.com/0LUCID0/BuildPali/issues).

## Build it yourself

You need JDK 21. In the folder of the repository, run:

```powershell
.\gradlew.bat assemble
```

The files are in each module's `mod-fabric-1_21_1/build/libs/`. Put them in your `mods` folder, except those ending in `-sources`.

To change the code or connect another mod, see [Contributing](CONTRIBUTING.md).

## License

[LGPL-3.0](LICENSE). The `api` module, for mods that connect to BuildPali, is [MIT](api/LICENSE).
