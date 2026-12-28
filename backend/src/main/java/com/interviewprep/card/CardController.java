package com.interviewprep.card;

import com.interviewprep.auth.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/cards")
public class CardController {

	private final DeckService decks;

	CardController(DeckService decks) {
		this.decks = decks;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public CardResponse create(@AuthenticationPrincipal CurrentUser user, @Valid @RequestBody CreateCardRequest body) {
		return decks.addOwnCard(user.getId(), body);
	}

}
