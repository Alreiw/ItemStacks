# ItemStacks Folia — 26.1-26.3

- Java: 25
- API baseline: Folia 26.1.2
- Commands: Bukkit command executor and tab completion for compatibility.
- Item max stack size: `ItemMeta#setMaxStackSize`.

Build from this directory (the directory containing `pom.xml`):

```bash
mvn clean package
```

Output: `target/ItemStacks-*.jar`.

The project has not been compiled or tested against a live Folia server here. Check that Folia actually has a server build for your exact Minecraft version before installing.


Build requirement: JDK 25. A JDK 21 compiler cannot compile this project (`invalid target release: 25`). This is a Java toolchain requirement, not a plugin source error.
