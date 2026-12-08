<p align="center">
    <a href="https://phplrt.org"><img src="https://avatars2.githubusercontent.com/u/49816277?s=128" width="128" alt="Phplrt" /></a>
</p>

## IntelliJ Plugin

This is a phplrt plugin for the IntelliJ-based IDEs
(PhpStorm, IntelliJ IDEA and the others), which adds the support of the
[PP3 grammars](https://phplrt.org/docs/basics/grammar).

- Syntax highlighting of `.pp3` files, with a page of its own in
  `Settings | Editor | Color Scheme`.
- Completion of directives, tokens, fragments, rules, lexer states, channels,
  settings, message placeholders and included files.
- Navigation to the declaration of a token, a fragment, a rule, a state and an
  included file.
- Find Usages and Rename of tokens, fragments and rules.
- PHP inside the reducers, when the PHP plugin is available: the code is a
  method of the parser, so `$this`, `self` and `static` are the parsers written
  in the project - the classes implementing `ParserInterface`.

| | |
|-|-|
| ![](https://plugins.jetbrains.com/files/36786/screenshot_de81cf3f-9608-4f8c-b121-b8b43abbec30) | ![](https://plugins.jetbrains.com/files/36786/screenshot_1c5eb0a2-235c-4bab-a01f-0880203ee913) |
| ![](https://plugins.jetbrains.com/files/36786/screenshot_4aa55a54-ae0a-4468-a0f9-805b26e2af84) | ![](https://plugins.jetbrains.com/files/36786/screenshot_ff656fcd-699f-4546-bc52-7b9fa4316142) |
| ![](https://plugins.jetbrains.com/files/36786/screenshot_a77c1386-8891-43ee-9755-e80af5a182f6) | ![](https://plugins.jetbrains.com/files/36786/screenshot_e82359b7-dec1-4726-9f18-156a84400446) |

### Building

A JDK is all it takes, the rest is downloaded by the wrapper of Gradle:

```sh
./gradlew buildPlugin   # build/distributions/*.zip
./gradlew test          # run the tests
./gradlew runIde        # start PhpStorm with the plugin installed
```

The archive is installed by `Settings | Plugins | ⚙ | Install Plugin from Disk`.

The plugin is compiled against PhpStorm, whose PHP plugin is what the reducers
are read by. An installed PhpStorm may be built against instead of a downloaded
one:

```sh
./gradlew test -PplatformLocalPath="/path/to/PhpStorm"
```

On Windows, `run-ide.bat` starts the installed PhpStorm with the plugin, using
the JDK it ships, so nothing else has to be set up:

```bat
run-ide.bat
run-ide.bat "C:\path\to\PhpStorm"
run-ide.bat download
```

And `build.bat` builds the archive the same way:

```bat
build.bat
build.bat 4.2.5
```

### Resources

- [Documentation](https://github.com/phplrt/phplrt/blob/4.x/README.md)
- [Repository](https://github.com/phplrt/phplrt)
    - [Issues](https://github.com/phplrt/phplrt/issues)
    - [Pull Requests](https://github.com/phplrt/phplrt/pulls)
