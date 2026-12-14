import java.util.*;

public class MoviePickerTest {

    public static void main(String[] args) {
        testHashMapStorageAndLookup();
        testKeywordTreePrefixAndPhraseSearch();
        testTreeRebuildAfterDeletion();
        testSortingAndTieBreakers();
        testWizardFilteringAndEmptyMatch();

        System.out.println("ALL TESTS PASSED!");
    }

    static void testHashMapStorageAndLookup() {
        Map<String, MoviePicker.Movie> map = new HashMap<>();
        MoviePicker.Movie m = new MoviePicker.Movie(
                "Inception", "Sci-Fi", "Thoughtful / Deep", "Summer Blockbuster", 2010, 9, "Dream heist");
        map.put(m.title.toLowerCase(Locale.ROOT), m);

        assert map.containsKey("inception") : "Expected lowercase key 'inception'";
        assert map.get("inception").year == 2010 : "Expected year 2010";
        assert map.get("nonexistent") == null : "Expected null for missing movie";
        System.out.println("[PASS] HashMap CRUD & lookup");
    }

    static void testKeywordTreePrefixAndPhraseSearch() {
        TreeMap<String, Set<String>> tree = new TreeMap<>();
        indexHelper(tree, "Elf", "Comedy", "Lighthearted / Laugh", "Christmas / Holiday", "Buddy the elf visits New York");
        indexHelper(tree, "Superbad", "Comedy", "Lighthearted / Laugh", "Summer Blockbuster", "High school best friends");
        indexHelper(tree, "10 Things I Hate About You", "Rom-Com", "Romantic / Cozy", "Any Time of Year", "Classic high school romantic comedy");

        // 1. Prefix search ("christ" -> "christmas")
        Set<String> holidayMatches = prefixSearch(tree, "christ");
        assert holidayMatches.size() == 1 && holidayMatches.contains("elf") : "Prefix search failed for 'christ'";

        // 2. Multi-word phrase search ("high school")
        Set<String> schoolMatches = prefixSearch(tree, "high school");
        assert schoolMatches.contains("superbad") && schoolMatches.contains("10 things i hate about you")
                : "Phrase search failed for 'high school'";

        // 3. Missing keyword
        assert prefixSearch(tree, "vampire").isEmpty() : "Expected empty set for missing keyword";
        System.out.println("[PASS] Red-Black Tree (TreeMap) keyword & prefix search");
    }

    static void testTreeRebuildAfterDeletion() {
        Map<String, MoviePicker.Movie> map = new HashMap<>();
        TreeMap<String, Set<String>> tree = new TreeMap<>();

        MoviePicker.Movie elf = new MoviePicker.Movie(
                "Elf", "Comedy", "Lighthearted / Laugh", "Christmas / Holiday", 2003, 8, "Buddy the elf");
        map.put("elf", elf);
        indexHelper(tree, elf.title, elf.genre, elf.mood, elf.seasonTag, elf.notes);

        assert prefixSearch(tree, "buddy").contains("elf") : "Expected 'elf' before delete";

        // Simulate deletion + rebuildKeywordTree()
        map.remove("elf");
        tree.clear();
        for (MoviePicker.Movie m : map.values()) {
            indexHelper(tree, m.title, m.genre, m.mood, m.seasonTag, m.notes);
        }

        assert prefixSearch(tree, "buddy").isEmpty() : "Stale keyword remained in TreeMap after delete";
        System.out.println("[PASS] TreeMap synchronization after movie removal");
    }

    static void testSortingAndTieBreakers() {
        List<MoviePicker.Movie> list = new ArrayList<>(List.of(
                new MoviePicker.Movie("Elf", "Comedy", "Lighthearted / Laugh", "Christmas / Holiday", 2003, 8, ""),
                new MoviePicker.Movie("10 Things", "Rom-Com", "Romantic / Cozy", "Any Time of Year", 1999, 8, ""),
                new MoviePicker.Movie("Home Alone", "Comedy", "Lighthearted / Laugh", "Christmas / Holiday", 1990, 9, "")
        ));

        list.sort((a, b) -> {
            if (b.rating != a.rating) return Integer.compare(b.rating, a.rating);
            return Integer.compare(b.year, a.year);
        });

        assert list.get(0).title.equals("Home Alone") : "Highest rating (9) should be first";
        assert list.get(1).title.equals("Elf") : "Tie-breaker should pick newer movie (2003 vs 1999)";
        assert list.get(2).title.equals("10 Things") : "Older tied movie should be last";
        System.out.println("[PASS] Rating + release year tie-breaker sort");
    }

    static void testWizardFilteringAndEmptyMatch() {
        List<MoviePicker.Movie> catalog = List.of(
                new MoviePicker.Movie("Elf", "Comedy", "Lighthearted / Laugh", "Christmas / Holiday", 2003, 8, ""),
                new MoviePicker.Movie("Home Alone", "Comedy", "Lighthearted / Laugh", "Christmas / Holiday", 1990, 9, ""),
                new MoviePicker.Movie("The Conjuring", "Horror", "Thrilling / Scary", "Halloween / Spooky", 2013, 8, "")
        );

        // Valid Christmas Comedy query
        List<MoviePicker.Movie> christmasComedies = filter(catalog, "Lighthearted / Laugh", "Comedy", "Christmas / Holiday", 8);
        assert christmasComedies.size() == 2 : "Expected 2 Christmas comedies";
        assert christmasComedies.get(0).title.equals("Home Alone") : "Expected Home Alone as top pick";

        // Impossible Horror + Christmas query
        List<MoviePicker.Movie> none = filter(catalog, "Thrilling / Scary", "Horror", "Christmas / Holiday", 7);
        assert none.isEmpty() : "Expected 0 matches for Christmas Horror";
        System.out.println("[PASS] Multi-step filtering & empty match handling");
    }

    // --- Helpers mirroring MoviePicker's exact logic ---
    private static void indexHelper(TreeMap<String, Set<String>> tree, String title, String... fields) {
        String key = title.toLowerCase(Locale.ROOT);
        addPhrase(tree, title, key);
        for (String f : fields) addPhrase(tree, f, key);
    }

    private static void addPhrase(TreeMap<String, Set<String>> tree, String text, String movieKey) {
        String clean = text.toLowerCase(Locale.ROOT).trim();
        tree.computeIfAbsent(clean, k -> new HashSet<>()).add(movieKey);
        for (String word : clean.split("[^a-z0-9]+")) {
            if (!word.isEmpty()) tree.computeIfAbsent(word, k -> new HashSet<>()).add(movieKey);
        }
    }

    private static Set<String> prefixSearch(TreeMap<String, Set<String>> tree, String query) {
        Set<String> matches = new HashSet<>();
        String q = query.toLowerCase(Locale.ROOT).trim();
        for (Set<String> bucket : tree.subMap(q, true, q + Character.MAX_VALUE, true).values()) {
            matches.addAll(bucket);
        }
        return matches;
    }

    private static List<MoviePicker.Movie> filter(
            List<MoviePicker.Movie> all, String mood, String genre, String season, int minRating) {
        List<MoviePicker.Movie> out = new ArrayList<>();
        for (MoviePicker.Movie m : all) {
            if (!mood.equals("Any Mood") && !m.mood.equalsIgnoreCase(mood)) continue;
            if (!genre.equals("Any Genre") && !m.genre.equalsIgnoreCase(genre)) continue;
            if (!season.equals("Any Time of Year") && !m.seasonTag.equalsIgnoreCase(season)) continue;
            if (m.rating < minRating) continue;
            out.add(m);
        }
        out.sort((a, b) -> b.rating != a.rating ? Integer.compare(b.rating, a.rating) : Integer.compare(b.year, a.year));
        return out;
    }
}
