# Movie & TV Show Tracker — Simple Java Desktop App

This is a complete rewrite using **Java Swing**. No MySQL, JavaFX, Maven, external libraries, API keys, or internet connection required.

## Open in VS Code
1. Install a **Java JDK 17 or newer** if you do not already have one. VS Code's **Extension Pack for Java** is recommended.
2. Open this folder in VS Code.
3. Open `MovieShowTracker.java` and click **Run** above the `main` method.

## Run from Terminal (Mac / Windows / Linux)
In the project folder:
```
javac -encoding UTF-8 MovieShowTracker.java
java MovieShowTracker
```
On Mac you can also double-click `run.command` (you may need to right-click > Open the first time, depending on macOS security settings). On Windows double-click `run.bat`.

## Features
- Add movies and TV shows with title, type, genre, release year, viewing status, rating (0–10), and notes
- Edit or delete a selected entry
- Search titles, genres, statuses, and notes
- Filter by movie or TV show; click column headers to sort
- Automatically saves to `~/.movie-show-tracker/collection.txt` after every change and reloads at startup

## Requirements
Java JDK 17+ (includes `javac` and `java`). Swing is included with the standard desktop JDK. No other installation is needed.

## Data structures and algorithms
Uses `ArrayList` for the collection, a linear search/filter over records, a sortable JTable, and Base64-encoded tab-separated local persistence. The application is designed as a simple coursework-friendly desktop tool.
