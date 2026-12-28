package com.interviewprep.ai;

import com.interviewprep.ai.AiProvider.Answer;
import com.interviewprep.ai.AiProvider.SuggestedSkill;
import com.interviewprep.ai.ExtractedSkill.Importance;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Asks the AI for the skills in a posting, and keeps only the answers that pass our checks. */
@Service
public class SkillExtractor {

	static final List<String> CATEGORIES = List.of("Language", "Framework", "Database", "Cloud", "Tool", "Concept",
			"Other");

	static final int MAX_SKILLS = 40;

	static final int MAX_NAME_LENGTH = 60;

	static final int MAX_EVIDENCE_LENGTH = 300;

	private static final Logger log = LoggerFactory.getLogger(SkillExtractor.class);

	private final AiProvider ai;

	SkillExtractor(AiProvider ai) {
		this.ai = ai;
	}

	/**
	 * NEVER makes Spring throw an error if a transaction is open. An AI call can take minutes, and it
	 * would hold a database connection the whole time.
	 */
	@Transactional(propagation = Propagation.NEVER)
	public List<ExtractedSkill> extract(String title, String description) {
		long start = System.nanoTime();
		Answer<List<SuggestedSkill>> answer = ai.extractSkills(title, description);
		List<ExtractedSkill> valid = validate(answer.content(), title + "\n" + description);
		log.info("AI call: purpose=extract_skills model={} inputTokens={} outputTokens={} ms={} suggested={} kept={}",
				answer.model(), answer.inputTokens(), answer.outputTokens(), (System.nanoTime() - start) / 1_000_000,
				answer.content().size(), valid.size());
		return valid;
	}

	static List<ExtractedSkill> validate(List<SuggestedSkill> suggestions, String posting) {
		String text = singleSpaced(posting);
		return suggestions.stream()
			.flatMap((suggestion) -> check(suggestion, text).stream())
			.limit(MAX_SKILLS)
			.toList();
	}

	private static Optional<ExtractedSkill> check(SuggestedSkill suggestion, String posting) {
		if (suggestion == null || suggestion.name() == null || suggestion.evidence() == null) {
			return Optional.empty();
		}
		String name = singleSpaced(suggestion.name());
		if (name.isEmpty() || name.length() > MAX_NAME_LENGTH) {
			return Optional.empty();
		}
		String category = CATEGORIES.contains(suggestion.category()) ? suggestion.category() : "Other";
		Importance importance = "NICE_TO_HAVE".equals(suggestion.importance()) ? Importance.NICE_TO_HAVE
				: Importance.REQUIRED;
		return findQuote(suggestion.evidence(), posting)
			.map((quote) -> new ExtractedSkill(name, category, importance, quote));
	}

	/**
	 * Looks for the quote in the posting, ignoring case and line breaks. Matches whole words only, or
	 * a quote of "R" would be found inside almost any word. Returns the posting's own wording.
	 */
	private static Optional<String> findQuote(String evidence, String posting) {
		String quote = singleSpaced(evidence);
		if (quote.isEmpty() || quote.length() > MAX_EVIDENCE_LENGTH) {
			return Optional.empty();
		}
		String before = Character.isLetterOrDigit(quote.codePointAt(0)) ? "(?<![\\p{L}\\p{N}])" : "";
		String after = Character.isLetterOrDigit(quote.codePointBefore(quote.length())) ? "(?![\\p{L}\\p{N}])" : "";
		Matcher matcher = Pattern
			.compile(before + Pattern.quote(quote) + after, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)
			.matcher(posting);
		return matcher.find() ? Optional.of(matcher.group()) : Optional.empty();
	}

	private static String singleSpaced(String text) {
		return text.replace("\0", "").replaceAll("[\\s\\u00a0]+", " ").strip();
	}

}
