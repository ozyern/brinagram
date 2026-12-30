package org.telegram.ui.Brinagram.calls;

import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Picks the sentences that carry the words a call kept coming back to, in the order they were said. */
final class CallDigest {

    private static final int MIN_WORD = 4, MIN_WORDS_IN_SENTENCE = 3, WORDS_PER_BREATH = 18;

    private CallDigest() {}

    static List<String> keyPoints(String text, int limit) {
        final List<String> sentences = sentences(text);
        final Map<String, Integer> weight = new HashMap<>();
        for (String sentence : sentences) {
            for (String word : words(sentence)) {
                weight.merge(word, 1, Integer::sum);
            }
        }
        final ArrayList<Integer> order = new ArrayList<>();
        final double[] score = new double[sentences.size()];
        for (int i = 0; i < score.length; i++) {
            final Set<String> words = words(sentences.get(i));
            double total = sentences.get(i).matches(".*\\d.*") ? 2 : 0;
            for (String word : words) {
                total += weight.get(word);
            }
            score[i] = total / Math.sqrt(Math.max(1, words.size()));
            if (sentences.get(i).split("\\s+").length >= MIN_WORDS_IN_SENTENCE) {
                order.add(i);
            }
        }
        Collections.sort(order, (a, b) -> Double.compare(score[b], score[a]));
        final ArrayList<Integer> kept = new ArrayList<>(order.subList(0, Math.min(limit, order.size())));
        Collections.sort(kept);
        final ArrayList<String> points = new ArrayList<>();
        for (int i : kept) {
            points.add(sentences.get(i));
        }
        return points;
    }

    /** Recognizers may return no punctuation at all, so long runs are also cut by length. */
    static List<String> sentences(String text) {
        final ArrayList<String> found = new ArrayList<>();
        final BreakIterator breaks = BreakIterator.getSentenceInstance();
        breaks.setText(text);
        for (int from = breaks.first(), to = breaks.next(); to != BreakIterator.DONE; from = to, to = breaks.next()) {
            final String sentence = text.substring(from, to).trim();
            if (sentence.isEmpty()) {
                continue;
            }
            final String[] words = sentence.split("\\s+");
            if (words.length <= WORDS_PER_BREATH * 2) {
                found.add(sentence);
                continue;
            }
            for (int i = 0; i < words.length; i += WORDS_PER_BREATH) {
                final StringBuilder part = new StringBuilder();
                for (int j = i; j < Math.min(words.length, i + WORDS_PER_BREATH); j++) {
                    part.append(part.length() == 0 ? "" : " ").append(words[j]);
                }
                found.add(part.toString());
            }
        }
        return found;
    }

    private static Set<String> words(String sentence) {
        final Set<String> words = new HashSet<>();
        for (String word : sentence.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{M}\\p{N}]+")) {
            if (word.length() >= MIN_WORD) {
                words.add(word);
            }
        }
        return words;
    }
}
