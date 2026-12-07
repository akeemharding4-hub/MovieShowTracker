import java.awt.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.table.*;

public class MovieSelector {
    static class Movie {
        String title, genre, mood, seasonTag, notes;
        int year, rating;

        Movie(String title, String genre, String mood, String seasonTag, int year, int rating, String notes) {
            this.title = title;
            this.genre = genre;
            this.mood = mood;
            this.seasonTag = seasonTag;
            this.year = year;
            this.rating = rating;
            this.notes = notes;
        }
    }

    // 1. HASH MAP: Primary O(1) storage for all movie details keyed by lowercase title
    private final Map<String, Movie> movieMap = new HashMap<>();

    // 2. SELF-BALANCING SEARCH TREE (Red-Black Tree): Indexes keywords & phrases -> matching movie keys
    private final TreeMap<String, Set<String>> keywordTree = new TreeMap<>();

    private final Path saveFile = Paths.get(System.getProperty("user.home"), ".movie-selector", "catalog.txt");
    private final DefaultTableModel model = new DefaultTableModel(
            new Object[]{"Title", "Genre", "Mood", "Season/Holiday", "Year", "Rating"}, 0) {
        public boolean isCellEditable(int r, int c) { return false; }
    };

    private final JTable table = new JTable(model);
    private final JTextField search = new JTextField(22);
    private final JComboBox<String> genreFilter = new JComboBox<>(
            new String[]{"All Genres", "Comedy", "Rom-Com", "Horror", "Action", "Drama", "Sci-Fi"});
    private final JLabel count = new JLabel(" ");
    private final List<String> visibleKeys = new ArrayList<>();
    private final JFrame frame = new JFrame("Smart Movie Selector");

    public MovieSelector() {
        load();
        if (movieMap.isEmpty()) {
            seedDefaultMovies();
            save();
        }
        rebuildKeywordTree();

        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(1020, 600);
        frame.setMinimumSize(new Dimension(780, 460));
        frame.setLocationRelativeTo(null);

        // Top Header & Search Controls
        JPanel top = new JPanel(new BorderLayout(12, 12));
        top.setBorder(BorderFactory.createEmptyBorder(16, 16, 12, 16));
        JLabel heading = new JLabel("Smart Movie Selector");
        heading.setFont(heading.getFont().deriveFont(Font.BOLD, 23f));
        top.add(heading, BorderLayout.NORTH);

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        controls.add(new JLabel("Keyword / Phrase Search:"));
        controls.add(search);
        controls.add(new JLabel("Genre:"));
        controls.add(genreFilter);
        top.add(controls, BorderLayout.SOUTH);
        frame.add(top, BorderLayout.NORTH);

        // Center Table
        table.setRowHeight(28);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getTableHeader().setReorderingAllowed(false);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder(0, 16, 0, 16));
        frame.add(scroll, BorderLayout.CENTER);

        // Bottom Toolbar
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setBorder(BorderFactory.createEmptyBorder(12, 16, 16, 16));
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));

        JButton pickForMe = new JButton("Help Me Pick a Movie!");
        pickForMe.setFont(pickForMe.getFont().deriveFont(Font.BOLD));
        JButton add = new JButton("Add Movie");
        JButton edit = new JButton("Edit Selected");
        JButton remove = new JButton("Delete Selected");
        JButton clear = new JButton("Reset Filters");

        actions.add(pickForMe);
        actions.add(add);
        actions.add(edit);
        actions.add(remove);
        actions.add(clear);
        bottom.add(actions, BorderLayout.WEST);
        bottom.add(count, BorderLayout.EAST);
        frame.add(bottom, BorderLayout.SOUTH);

        // Listeners
        search.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { refresh(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { refresh(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { refresh(); }
        });
        genreFilter.addActionListener(e -> refresh());
        clear.addActionListener(e -> { search.setText(""); genreFilter.setSelectedIndex(0); });
        pickForMe.addActionListener(e -> runRecommendationWizard());
        add.addActionListener(e -> editDialog(null));
        edit.addActionListener(e -> {
            String key = selectedKey();
            if (key != null) editDialog(movieMap.get(key));
        });
        remove.addActionListener(e -> {
            String key = selectedKey();
            if (key != null && JOptionPane.showConfirmDialog(frame,
                    "Delete '" + movieMap.get(key).title + "'?", "Confirm deletion",
                    JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
                movieMap.remove(key);
                rebuildKeywordTree();
                save();
                refresh();
            }
        });

        refresh();
        frame.setVisible(true);
    }

    // 3. INTERACTIVE QUESTIONNAIRE FLOW
    private void runRecommendationWizard() {
        String[] moods = {"Any Mood", "Lighthearted / Laugh", "Romantic / Cozy", "Thrilling / Scary", "Adrenaline / Exciting", "Thoughtful / Deep"};
        String chosenMood = (String) JOptionPane.showInputDialog(
                frame, "Step 1: What kind of mood are you in right now?",
                "Movie Selector - Step 1 of 4", JOptionPane.QUESTION_MESSAGE, null, moods, moods[0]);
        if (chosenMood == null) return;

        String[] genres = {"Any Genre", "Comedy", "Rom-Com", "Horror", "Action", "Drama", "Sci-Fi"};
        String chosenGenre = (String) JOptionPane.showInputDialog(
                frame, "Step 2: Do you have a specific genre in mind?",
                "Movie Selector - Step 2 of 4", JOptionPane.QUESTION_MESSAGE, null, genres, genres[0]);
        if (chosenGenre == null) return;

        String[] seasons = {"Any Time of Year", "Christmas / Holiday", "Halloween / Spooky", "Summer Blockbuster"};
        String chosenSeason = (String) JOptionPane.showInputDialog(
                frame, "Step 3: What is the time of year or seasonal vibe?",
                "Movie Selector - Step 3 of 4", JOptionPane.QUESTION_MESSAGE, null, seasons, seasons[0]);
        if (chosenSeason == null) return;

        String[] minRatings = {"Any Rating", "7+ / 10", "8+ / 10", "9+ / 10"};
        String chosenRating = (String) JOptionPane.showInputDialog(
                frame, "Step 4: Minimum critic/user rating?",
                "Movie Selector - Step 4 of 4", JOptionPane.QUESTION_MESSAGE, null, minRatings, minRatings[0]);
        if (chosenRating == null) return;

        int minScore = chosenRating.equals("Any Rating") ? 0 : Character.getNumericValue(chosenRating.charAt(0));

        // Filter candidates from the HashMap
        List<Movie> candidates = new ArrayList<>();
        for (Movie m : movieMap.values()) {
            if (!chosenMood.equals("Any Mood") && !m.mood.equalsIgnoreCase(chosenMood)) continue;
            if (!chosenGenre.equals("Any Genre") && !m.genre.equalsIgnoreCase(chosenGenre)) continue;
            if (!chosenSeason.equals("Any Time of Year") && !m.seasonTag.equalsIgnoreCase(chosenSeason)) continue;
            if (m.rating < minScore) continue;
            candidates.add(m);
        }

        if (candidates.isEmpty()) {
            JOptionPane.showMessageDialog(frame,
                    "No exact match found for that combination! Try broadening one of your answers.",
                    "No Exact Match", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        // 4. SORTING: Sort candidates by highest rating first, then newest release year
        sortMovies(candidates);

        Movie bestPick = candidates.get(0);
        StringBuilder msg = new StringBuilder();
        msg.append("Best Movie For You Tonight:\n\n")
           .append("Title: ").append(bestPick.title).append(" (").append(bestPick.year).append(")\n")
           .append("Genre: ").append(bestPick.genre).append(" | Mood: ").append(bestPick.mood).append("\n")
           .append("Season Tag: ").append(bestPick.seasonTag).append(" | Rating: ").append(bestPick.rating).append("/10\n")
           .append("Why watch: ").append(bestPick.notes);

        if (candidates.size() > 1) {
            msg.append("\n\nRunner-up: ").append(candidates.get(1).title)
               .append(" (").append(candidates.get(1).rating).append("/10)");
        }

        JOptionPane.showMessageDialog(frame, msg.toString(), "Your Movie Recommendation", JOptionPane.INFORMATION_MESSAGE);
    }

    // Explicit Merge/Comparator Sort for movie options
    private void sortMovies(List<Movie> list) {
        list.sort((a, b) -> {
            if (b.rating != a.rating) return Integer.compare(b.rating, a.rating);
            return Integer.compare(b.year, a.year);
        });
    }

    // Populate the Red-Black Tree (TreeMap) with words and phrases for O(log n) lookup
    private void rebuildKeywordTree() {
        keywordTree.clear();
        for (Map.Entry<String, Movie> entry : movieMap.entrySet()) {
            String key = entry.getKey();
            Movie m = entry.getValue();
            indexPhrase(m.title, key);
            indexPhrase(m.genre, key);
            indexPhrase(m.mood, key);
            indexPhrase(m.seasonTag, key);
            indexPhrase(m.notes, key);
        }
    }

    private void indexPhrase(String text, String movieKey) {
        if (text == null || text.isBlank()) return;
        String clean = text.toLowerCase(Locale.ROOT).trim();
        // Index full phrase
        keywordTree.computeIfAbsent(clean, k -> new HashSet<>()).add(movieKey);
        // Index individual words for keyword matching
        for (String word : clean.split("[^a-z0-9]+")) {
            if (!word.isEmpty()) {
                keywordTree.computeIfAbsent(word, k -> new HashSet<>()).add(movieKey);
            }
        }
    }

    // Query the self-balancing TreeMap using range/prefix lookup
    private Set<String> searchTree(String query) {
        Set<String> matches = new HashSet<>();
        String end = query + Character.MAX_VALUE;
        for (Set<String> bucket : keywordTree.subMap(query, true, end, true).values()) {
            matches.addAll(bucket);
        }
        return matches;
    }

    private String selectedKey() {
        int row = table.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(frame, "Select a movie row first.");
            return null;
        }
        return visibleKeys.get(row);
    }

    private void refresh() {
        String q = search.getText().trim().toLowerCase(Locale.ROOT);
        String selectedGenre = (String) genreFilter.getSelectedItem();

        Set<String> treeMatches = q.isEmpty() ? movieMap.keySet() : searchTree(q);
        List<Movie> filtered = new ArrayList<>();

        for (String key : treeMatches) {
            Movie m = movieMap.get(key);
            if (m == null) continue;
            if (!"All Genres".equals(selectedGenre) && !m.genre.equalsIgnoreCase(selectedGenre)) continue;
            filtered.add(m);
        }

        // Sort displayed movies by rating and year
        sortMovies(filtered);

        model.setRowCount(0);
        visibleKeys.clear();
        for (Movie m : filtered) {
            visibleKeys.add(m.title.toLowerCase(Locale.ROOT));
            model.addRow(new Object[]{m.title, m.genre, m.mood, m.seasonTag, m.year, m.rating + "/10"});
        }
        count.setText(visibleKeys.size() + " shown / " + movieMap.size() + " in catalog");
    }

    private void editDialog(Movie old) {
        JTextField title = new JTextField(old == null ? "" : old.title, 25);
        JComboBox<String> genre = new JComboBox<>(new String[]{"Comedy", "Rom-Com", "Horror", "Action", "Drama", "Sci-Fi"});
        JComboBox<String> mood = new JComboBox<>(new String[]{"Lighthearted / Laugh", "Romantic / Cozy", "Thrilling / Scary", "Adrenaline / Exciting", "Thoughtful / Deep"});
        JComboBox<String> season = new JComboBox<>(new String[]{"Any Time of Year", "Christmas / Holiday", "Halloween / Spooky", "Summer Blockbuster"});
        JTextField year = new JTextField(old == null ? "" : String.valueOf(old.year), 8);
        JSpinner rating = new JSpinner(new SpinnerNumberModel(old == null ? 8 : old.rating, 1, 10, 1));
        JTextArea notes = new JTextArea(old == null ? "" : old.notes, 4, 25);
        notes.setLineWrap(true);
        notes.setWrapStyleWord(true);

        if (old != null) {
            genre.setSelectedItem(old.genre);
            mood.setSelectedItem(old.mood);
            season.setSelectedItem(old.seasonTag);
        }

        JPanel fields = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(5, 5, 5, 5);
        c.fill = GridBagConstraints.HORIZONTAL;
        String[] labels = {"Title *", "Genre", "Mood", "Season / Holiday", "Release Year", "Rating (1-10)", "Keywords / Description"};
        JComponent[] values = {title, genre, mood, season, year, rating, new JScrollPane(notes)};

        for (int i = 0; i < labels.length; i++) {
            c.gridx = 0; c.gridy = i; c.weightx = 0; fields.add(new JLabel(labels[i]), c);
            c.gridx = 1; c.weightx = 1; fields.add(values[i], c);
        }

        while (true) {
            int choice = JOptionPane.showConfirmDialog(frame, fields, old == null ? "Add Movie" : "Edit Movie",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (choice != JOptionPane.OK_OPTION) return;

            String t = title.getText().trim();
            int y;
            try { y = Integer.parseInt(year.getText().trim()); } catch (NumberFormatException ex) { y = 0; }
            if (t.isEmpty()) { JOptionPane.showMessageDialog(frame, "Title is required."); continue; }
            if (y < 1880 || y > 2200) { JOptionPane.showMessageDialog(frame, "Enter a valid year (1880-2200)."); continue; }

            if (old != null) movieMap.remove(old.title.toLowerCase(Locale.ROOT));
            Movie next = new Movie(t, (String) genre.getSelectedItem(), (String) mood.getSelectedItem(),
                    (String) season.getSelectedItem(), y, (Integer) rating.getValue(), notes.getText());
            movieMap.put(t.toLowerCase(Locale.ROOT), next);

            rebuildKeywordTree();
            save();
            refresh();
            return;
        }
    }

    private void seedDefaultMovies() {
        List<Movie> defaults = List.of(
            new Movie("Elf", "Comedy", "Lighthearted / Laugh", "Christmas / Holiday", 2003, 8, "Buddy the elf visits New York for Christmas cheer"),
            new Movie("Home Alone", "Comedy", "Lighthearted / Laugh", "Christmas / Holiday", 1990, 9, "Kid defends his house from burglars during Christmas"),
            new Movie("Love Actually", "Rom-Com", "Romantic / Cozy", "Christmas / Holiday", 2003, 8, "Interlocking holiday romance stories in London"),
            new Movie("10 Things I Hate About You", "Rom-Com", "Romantic / Cozy", "Any Time of Year", 1999, 8, "Classic high school romantic comedy"),
            new Movie("The Conjuring", "Horror", "Thrilling / Scary", "Halloween / Spooky", 2013, 8, "Paranormal investigators haunted farmhouse"),
            new Movie("Get Out", "Horror", "Thrilling / Scary", "Any Time of Year", 2017, 9, "Psychological thriller suspense weekend visit"),
            new Movie("Superbad", "Comedy", "Lighthearted / Laugh", "Summer Blockbuster", 2007, 8, "High school best friends chaotic party night"),
            new Movie("Inception", "Sci-Fi", "Thoughtful / Deep", "Summer Blockbuster", 2010, 9, "Dream heist mind-bending sci-fi action"),
            new Movie("Mad Max: Fury Road", "Action", "Adrenaline / Exciting", "Summer Blockbuster", 2015, 9, "High-octane desert chase action")
        );
        for (Movie m : defaults) {
            movieMap.put(m.title.toLowerCase(Locale.ROOT), m);
        }
    }

    private static String enc(String s) { return Base64.getEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8)); }
    private static String dec(String s) { return new String(Base64.getDecoder().decode(s), StandardCharsets.UTF_8); }

    private void save() {
        try {
            Files.createDirectories(saveFile.getParent());
            Path temp = Files.createTempFile(saveFile.getParent(), "selector-", ".tmp");
            try (BufferedWriter w = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                for (Movie x : movieMap.values()) {
                    w.write(String.join("\t", enc(x.title), enc(x.genre), enc(x.mood),
                            enc(x.seasonTag), String.valueOf(x.year), String.valueOf(x.rating), enc(x.notes)));
                    w.newLine();
                }
            }
            Files.move(temp, saveFile, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(frame, "Unable to save catalog:\n" + ex.getMessage(), "Save error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void load() {
        if (!Files.exists(saveFile)) return;
        try {
            for (String line : Files.readAllLines(saveFile, StandardCharsets.UTF_8)) {
                String[] a = line.split("\t", -1);
                if (a.length != 7) continue;
                try {
                    Movie m = new Movie(dec(a[0]), dec(a[1]), dec(a[2]), dec(a[3]),
                            Integer.parseInt(a[4]), Integer.parseInt(a[5]), dec(a[6]));
                    movieMap.put(m.title.toLowerCase(Locale.ROOT), m);
                } catch (RuntimeException ignored) {}
            }
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(null, "Could not read saved data: " + ex.getMessage());
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(MovieSelector::new);
    }
}
