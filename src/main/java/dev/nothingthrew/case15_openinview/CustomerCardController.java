package dev.nothingthrew.case15_openinview;

import dev.nothingthrew.case15_openinview.CustomerCards.Card;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
class CustomerCardController {

    private final CustomerCards cards;

    CustomerCardController(CustomerCards cards) {
        this.cards = cards;
    }

    @GetMapping("/case15/customers/{id}/card")
    Card card(@PathVariable long id) {
        return cards.cardFor(id);
    }

    @GetMapping("/case15/customers/{id}/card-without-access-log")
    Card cardWithoutAccessLog(@PathVariable long id) {
        return cards.cardWithoutAccessLogFor(id);
    }
}
