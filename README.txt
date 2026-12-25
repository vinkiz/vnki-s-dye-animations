vnki's dye animations - source files (Minecraft 26.2, Fabric)

1. At fabricmc.net/develop, open the template mod generator. Pick 26.2,
   package name com.example.dyepop, turn OFF "split client and common sources".
2. Unzip the template, then copy the "src" folder from this zip into it.
3. In src/main/resources/fabric.mod.json set:
     "name": "vnki's dye animations"
   and add inside "entrypoints" (comma after the entry already there):
     "client": ["com.example.dyepop.VnkiDyes"]
4. Run ./gradlew build (Windows: gradlew.bat build) with Java 25.
5. Put the jar from build/libs (not -sources) and Fabric API in your mods folder.

In game: /vnkidyes (menu), /dyetest (preview).
This code has not been compiled yet.
