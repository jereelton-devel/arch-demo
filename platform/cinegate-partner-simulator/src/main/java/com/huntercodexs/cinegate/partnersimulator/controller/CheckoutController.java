package com.huntercodexs.cinegate.partnersimulator.controller;

import com.huntercodexs.cinegate.partnersimulator.config.error.ApiErrorDto;
import com.huntercodexs.cinegate.partnersimulator.dto.checkout.CardPaymentRequestDto;
import com.huntercodexs.cinegate.partnersimulator.dto.checkout.CheckoutChargeDto;
import com.huntercodexs.cinegate.partnersimulator.service.CheckoutService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

/**
 * Public checkout of the simulated partner (spec 034), used by the Cine Demo app (card checkout page) and by the bank
 * of the payer, which looks up the PIX before paying it (spec 042). Outside the API prefix: no X-Api-Key (the customer does not have it; the random
 * charge id is the payment link) and no injected faults. Works with the demo controls disabled, like the checkout of
 * a real partner.
 */
@RestController
@RequestMapping(path = "${checkout.prefix}", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Checkout", description = "Customer checkout of the partner: card and PIX (spec 034)")
@ApiResponse(responseCode = "404", description = "Charge not found (9013)",
        content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
public class CheckoutController {

    private static final String CHARGE = "/charges/{chargeId:[A-Za-z0-9-]{1,64}}";

    @Autowired
    CheckoutService service;

    @Operation(summary = "Charge summary shown in the checkout page")
    @GetMapping(CHARGE)
    public CheckoutChargeDto get(@PathVariable String chargeId) {
        return service.view(chargeId);
    }

    @Operation(summary = "Find the charge of a PIX \"copia e cola\" (bank of the payer, before paying)")
    @ApiResponse(responseCode = "422", description = "Not a PIX code of a charge (9021)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @GetMapping("/pix")
    public CheckoutChargeDto findByPixCode(@RequestParam("code") String code) {
        return service.viewPix(code);
    }

    @Operation(summary = "Pay a card charge (test cards decide the outcome; the card data is not stored)")
    @ApiResponse(responseCode = "400", description = "Invalid card data (9019)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "409", description = "Another payment method (9020), expired (9016) or not pending (9017)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping(path = CHARGE + "/card-payments", consumes = MediaType.APPLICATION_JSON_VALUE)
    public CheckoutChargeDto payWithCard(@PathVariable String chargeId, @RequestBody CardPaymentRequestDto request) {
        return service.payWithCard(chargeId, request);
    }

    @Operation(summary = "Pay a debit card charge: the bank of the card authorizes and debits (spec 043)")
    @ApiResponse(responseCode = "400", description = "Invalid card data (9019)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "422", description = "Declined, with the reason; the charge stays pending (9027)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "502", description = "The bank of the card did not answer (9026)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping(path = CHARGE + "/debit-payments", consumes = MediaType.APPLICATION_JSON_VALUE)
    public CheckoutChargeDto payWithDebit(@PathVariable String chargeId, @RequestBody CardPaymentRequestDto request) {
        return service.payWithDebit(chargeId, request);
    }
}
