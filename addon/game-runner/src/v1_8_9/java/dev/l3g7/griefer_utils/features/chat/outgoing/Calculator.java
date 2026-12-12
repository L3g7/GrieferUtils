/*
 * This file is part of GrieferUtils (https://github.com/L3g7/GrieferUtils).
 * Copyright (c) L3g7.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package dev.l3g7.griefer_utils.features.chat.outgoing;

import com.google.common.base.Strings;
import dev.l3g7.griefer_utils.core.api.event_bus.EventListener;
import dev.l3g7.griefer_utils.core.api.file_provider.Singleton;
import dev.l3g7.griefer_utils.core.api.misc.Constants;
import dev.l3g7.griefer_utils.core.api.misc.Named;
import dev.l3g7.griefer_utils.core.api.reflection.Reflection;
import dev.l3g7.griefer_utils.core.events.GuiScreenEvent.KeyboardInputEvent;
import dev.l3g7.griefer_utils.core.events.MessageEvent.MessageReceiveEvent;
import dev.l3g7.griefer_utils.core.events.MessageEvent.MessageSendEvent;
import dev.l3g7.griefer_utils.core.events.network.ServerEvent.ServerSwitchEvent;
import dev.l3g7.griefer_utils.core.misc.AuctionHouseCheck;
import dev.l3g7.griefer_utils.core.misc.ChatQueue;
import dev.l3g7.griefer_utils.core.misc.ServerCheck;
import dev.l3g7.griefer_utils.core.misc.TickScheduler;
import dev.l3g7.griefer_utils.core.misc.griefer_games.Balances;
import dev.l3g7.griefer_utils.core.settings.types.*;
import dev.l3g7.griefer_utils.features.Feature;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.network.NetworkPlayerInfo;
import org.lwjgl.input.Keyboard;
import org.mariuszgromada.math.mxparser.Expression;
import org.mariuszgromada.math.mxparser.License;
import org.mariuszgromada.math.mxparser.mXparser;

import java.math.BigDecimal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static dev.l3g7.griefer_utils.core.api.bridges.LabyBridge.display;
import static dev.l3g7.griefer_utils.core.api.bridges.LabyBridge.labyBridge;
import static dev.l3g7.griefer_utils.core.api.misc.Constants.PAYMENT_SEND_PATTERN;
import static dev.l3g7.griefer_utils.core.api.misc.Constants.UNFORMATTED_PLAYER_NAME_PATTERN;
import static dev.l3g7.griefer_utils.core.misc.griefer_games.Balances.getBalance;
import static dev.l3g7.griefer_utils.core.util.MinecraftUtil.*;
import static dev.l3g7.griefer_utils.features.chat.outgoing.Calculator.WithdrawAction.SUGGEST;
import static java.math.BigDecimal.ZERO;
import static java.math.RoundingMode.*;
import static java.util.Locale.GERMAN;
import static java.util.regex.Pattern.CASE_INSENSITIVE;
import static org.lwjgl.input.Keyboard.KEY_TAB;

@Singleton
public class Calculator extends Feature {

	private final DropDownSetting<WithdrawAction> autoWithdraw = DropDownSetting.create(WithdrawAction.class)
		.name("Auto. abheben")
		.description("Ob automatisch Geld abgehoben werden soll, wenn man nicht genügend für die gewünschte Bezahlung auf dem Konto hat.")
		.icon("bank")
		.defaultValue(SUGGEST);

	private final SwitchSetting starPlaceholder = SwitchSetting.create()
		.name("\"*\"-Placeholder")
		.description("Aktiviert den * Placeholder, mit dem sich das gesamte Guthaben einzahlen, abheben oder überweisen lässt.")
		.icon("bank")
		.defaultValue(true);

	private final StringSetting prefix = StringSetting.create()
		.name("Präfix")
		.description("Der Präfix für Berechnungen ohne abgeschickter Chatnachricht."
			+ "\nDas Ergebnis wird automatisch in die Zwischenablage kopiert.")
		.icon("name_tag")
		.defaultValue("/c ");

	private final StringSetting placeholderStart = StringSetting.create()
		.name("Placeholder Anfang")
		.description("Welches Zeichen den Anfang des Placeholders markieren soll.")
		.icon("book_and_quill")
		.defaultValue("{")
		.callback(this::updatePlaceholderPattern)
		.validator(s -> !s.isEmpty())
		.maxLength(1);

	private final StringSetting placeholderEnd = StringSetting.create()
		.name("Placeholder Ende")
		.description("Welches Zeichen das Ende des Placeholders markieren soll.")
		.icon("book_and_quill")
		.defaultValue("}")
		.callback(this::updatePlaceholderPattern)
		.validator(s -> !s.isEmpty())
		.maxLength(1);

	private final SwitchSetting placeholder = SwitchSetting.create()
		.name("Placeholder in Nachrichten")
		.icon("book_and_quill")
		.defaultValue(true)
		.subSettings(placeholderStart, placeholderEnd);

	private final SwitchSetting autoEquationDetect = SwitchSetting.create()
		.name("Automatische Gleichungserkennung")
		.description("Erkennt automatisch in einer Nachricht eingebettete Gleichungen, auch wenn sie nicht mit {} eingerahmt sind.")
		.icon("cpu");

	public final SwitchSetting inlineCalculation = SwitchSetting.create()
		.name("Inline-Berechnungen")
		.description("Berechnet automatisch in den Chat eingegebene Rechnungen beim Drücken der Tab-Taste.")
		.icon("command_suggestions")
		.defaultValue(true)
		.since("2.4-BETA-1");

	private final NumberSetting decimalPlaces = NumberSetting.create()
		.name("Nachkommastellen")
		.description("Auf wie viele Nachkommastellen das Ergebnis gerundet werden soll.")
		.icon("measurement")
		.defaultValue(2)
		.min(0).max(98);

	@MainElement
	private final SwitchSetting enabled = SwitchSetting.create()
		.name("Rechner")
		.description("Ein Rechner in Nachrichten.")
		.icon("calculator")
		.subSettings(decimalPlaces, HeaderSetting.create(),
			autoWithdraw, starPlaceholder, placeholder, autoEquationDetect, inlineCalculation, prefix);

	private static final Pattern SIMPLE_EQUATION_PATTERN = Pattern.compile("(?:^|(?: |^)[^/\\n][^ \\r\\n]* )(?<match>(?<equation>[+-]?\\d+(?:[.,]\\d+)?[mk]?(?: *[*+\\-/] *[+-]?\\d+(?:[.,]\\d+)?[mk]?)*))(?= |$)", CASE_INSENSITIVE);
	private static final Pattern PAYMENT_COMMAND_PATTERN = Pattern.compile(String.format("/pay (?<recipient>%s|\\*) (?<amount>.+)", UNFORMATTED_PLAYER_NAME_PATTERN), CASE_INSENSITIVE);
	private static final BigDecimal THOUSAND = new BigDecimal(1000);

	private Pattern placeholderPattern;
	private String escapedPlaceholderPattern = "\\\\([{}])";
	private BigDecimal lastPayment = ZERO;
	private String lastPaymentReceiver;

	private Calculator() {
		updatePlaceholderPattern();
		License.iConfirmNonCommercialUse("grieferutils@l3g7.dev");
		mXparser.changeLanguageTo(GERMAN);
	}

	private void updatePlaceholderPattern() {
		if (placeholderStart.get().isEmpty() || placeholderEnd.get().isEmpty())
			return;

		String start = placeholderStart.get();
		String end = placeholderEnd.get();
		placeholder.description("Ermöglicht in einer Nachricht eingebettete Gleichungen, indem sie mit " + start + end + " eingerahmt werden, solange keines der Zeichen mit einem \\ escaped wurde.");

		start = Pattern.quote(start);
		end = Pattern.quote(end);
		String patternEnd;

		if (placeholderEnd.get().equals("\\"))
			patternEnd = "\\\\]+)\\\\)(?!\\\\)";
		else
			patternEnd = String.format("%s]*[^\\\\])%s)", end, end);

		placeholderPattern = Pattern.compile(String.format("(?<!\\\\)(?<match>%s(?<equation>[^%s", start, patternEnd));
		escapedPlaceholderPattern = String.format("\\\\(%s|%s)", start, end);

	}

	@EventListener
	public void onServerSwitch(ServerSwitchEvent event) {
		lastPaymentReceiver = null;
	}

	@EventListener
	public void onTabComplete(KeyboardInputEvent.Pre event) {
		if (!inlineCalculation.get())
			return;

		if (!(event.gui instanceof GuiChat gui))
			return;

		if (!Keyboard.getEventKeyState() || Keyboard.getEventKey() != KEY_TAB)
			return;

		double result = Double.NaN;
		GuiTextField field = Reflection.get(gui, "inputField");
		if (!field.getSelectedText().isEmpty()) {
			// Auto-complete selected equation
			result = calculate(field.getSelectedText(), false);
			if (Double.isNaN(result))
				return;
		} else {
			// Backtrack until equation is valid
			String fullText = field.getText().substring(0, field.getCursorPosition());

			equationDetection:
			for (int start = 0; start < fullText.length(); start++) {
				String text = fullText.substring(start);

				// Check for player names
				if (start != 0 && fullText.charAt(start - 1) != ' ')
					continue; // non-whitespace chars directly in front of the equation -> probably part of a player name

				for (int j = 0; j < text.length() - 1; j++) {
					if (Character.isAlphabetic(text.charAt(j)) && Character.isDigit(text.charAt(j + 1)))
						continue equationDetection; // letter followed by digit -> probably part of a player name
				}

				for (NetworkPlayerInfo networkPlayerInfo : mc().getNetHandler().getPlayerInfoMap()) {
					if (networkPlayerInfo.getGameProfile().getName().toLowerCase().startsWith(text.toLowerCase()))
						continue equationDetection;
				}

				// Calculate
				result = calculate(text, false);
				if (Double.isNaN(result))
					continue;

				field.setSelectionPos(start);
				break;
			}
		}

		if (Double.isNaN(result) || Double.isInfinite(result))
			return;

		int decPlaces = Math.min(Math.max(decimalPlaces.get(), 0), 98);
		String strResult = Constants.DECIMAL_FORMAT_98.format(new BigDecimal(result).setScale(decPlaces, HALF_UP)).replace(".", "");
		field.writeText(strResult);

		event.cancel();
	}

	@EventListener
	public void onMessageReceive(MessageReceiveEvent event) {
		if (!ServerCheck.isOnGrieferGames())
			return;

		Matcher paymentMatcher = PAYMENT_SEND_PATTERN.matcher(event.message.getFormattedText());
		if (paymentMatcher.matches()) {
			lastPaymentReceiver = null;
			return;
		}


		/* ************* *
		 * Auto-Withdraw *
		 * ************* */
		if (event.message.getFormattedText().equals("§r§cFehler:§r§4 §r§4Du hast nicht genug Guthaben.§r")) {
			event.cancel();
			BigDecimal moneyRequired = lastPayment.subtract(getBalance()).setScale(0, CEILING).max(THOUSAND);
			BigDecimal difference = moneyRequired.subtract(new BigDecimal(Balances.getBankBalance()));

			// Bank balance is smaller than money required, unable to withdraw
			if (difference.compareTo(ZERO) > 0) {
				display(Constants.ADDON_PREFIX + "§r§4⚠ §cDir fehlen %s$. §4⚠§r", difference.toPlainString());
			} else {
				// Withdraw difference
				switch (autoWithdraw.get()) {
					case SUGGEST -> suggest("/bank abheben %d", moneyRequired.toBigInteger());
					case SEND -> {
						send("/bank abheben %d", moneyRequired.toBigInteger());
						suggest("/pay %s %s", lastPaymentReceiver, lastPayment.toPlainString());
					}
				}
			}
		}
	}

	@EventListener
	public void onMessageSend(MessageSendEvent event) {
		if (event.message.equalsIgnoreCase(prefix.get().trim())) {
			event.cancel();
			display(Constants.ADDON_PREFIX + "§cSyntax: " + prefix.get().trim() + " [Rechnung]");
			return;
		}

		String msg = event.message.toLowerCase();

		if (msg.startsWith("/pholo "))
			return;

		if (msg.startsWith(prefix.get().trim().toLowerCase() + " ")) {
			event.cancel();

			String message = msg.substring(prefix.get().trim().length()).trim();
			double exp = calculate(message, true);
			if (Double.isNaN(exp))
				return;

			int decPlaces = Math.min(Math.max(decimalPlaces.get(), 0), 98);
			String text = Constants.DECIMAL_FORMAT_98.format(new BigDecimal(exp).setScale(decPlaces, HALF_UP));
			display(Constants.ADDON_PREFIX + "Ergebnis: " + text);
			labyBridge.copyText(text.replace(".", ""));
			return;
		}

		if (!ServerCheck.isOnGrieferGames() || world() == null)
			return;

		// Save payment (for auto-withdraw)
		Matcher paymentMatcher = PAYMENT_COMMAND_PATTERN.matcher(event.message);
		if (paymentMatcher.matches()) {
			lastPaymentReceiver = paymentMatcher.group("recipient");
			try {
				double result = calculate(paymentMatcher.group("amount").replace(",", ""), false);
				if (!Double.isNaN(result))
					lastPayment = BigDecimal.valueOf(result);
			} catch (NumberFormatException e) {
				// Ignore command - GrieferGames will display an error, so we don't have to
				return;
			}
		}

		// If /bank abheben with the exact difference was sent and withdraw is SUGGEST
		if (lastPaymentReceiver != null && msg.startsWith("/bank abheben")) {
			BigDecimal moneyRequired = lastPayment.subtract(getBalance()).setScale(0, CEILING).max(THOUSAND);
			if (msg.equals(String.format("/bank abheben %d", moneyRequired.toBigInteger())) && autoWithdraw.get() == SUGGEST) {
				String amount = lastPayment.equals(ZERO) ? "0.001" : lastPayment.stripTrailingZeros().toPlainString();

				// Wait 1 tick (chat screen still open)
				TickScheduler.runNextRenderTick(() -> suggest("/pay %s %s", lastPaymentReceiver, amount));
				return;
			}
		}

		/* ****************** *
		 *  Star placeholder  *
		 * ****************** */
		if (msg.equals("/bank einzahlen *") && starPlaceholder.get()) {
			event.cancel();
			if (getBalance().compareTo(THOUSAND) < 0) {
				if (Balances.getBankBalance() < 1000) {
					display(Constants.ADDON_PREFIX + "§r§4⚠ §cDir fehlen %s$. §4⚠§r", THOUSAND.subtract(getBalance()).toPlainString());
				} else {
					send("/bank abheben 1000");
					send("/bank einzahlen %d", getBalance().add(THOUSAND).setScale(0, FLOOR).toBigInteger());
				}
			} else
				send("/bank einzahlen %d", getBalance().setScale(0, FLOOR).toBigInteger());
			return;
		} else if (msg.equals("/bank abheben *") && starPlaceholder.get()) {
			long balance = Balances.getBankBalance();
			if (balance < 1000)
				display(Constants.ADDON_PREFIX + "§r§4⚠ §cDir fehlen %s$. §4⚠§r", (1000 - balance));
			else
				send("/bank abheben %d", balance);
			event.cancel();
			return;
		} else if (starPlaceholder.get()) {
			Matcher matcher = Pattern.compile(String.format("/pay %s \\*", UNFORMATTED_PLAYER_NAME_PATTERN)).matcher(msg);
			if (matcher.matches()) {
				send("/pay %s %s", matcher.group("player"), getBalance().stripTrailingZeros().toPlainString());
				event.cancel();
				return;
			}
		}

		/* ************* *
		 *    Equation   *
		 * ************* */
		if ((shouldEvalEquations(msg) && evalEquations(SIMPLE_EQUATION_PATTERN, event))
			|| (placeholder.get() && evalEquations(placeholderPattern, event))) {
			event.cancel();
			return;
		}

		if (!msg.contains("\\"))
			return;

		String unescapedMessage = event.message.replaceAll(escapedPlaceholderPattern, "$1");
		if (event.message.equals(unescapedMessage))
			return;

		event.cancel();
		sendResult(unescapedMessage);
	}

	private boolean shouldEvalEquations(String msg) {
		if (!ServerCheck.isOnGrieferGames())
			return false;

		if (msg.startsWith("/pay ") || msg.startsWith("/bank "))
			return true;

		if (!autoEquationDetect.get())
			return false;

		return !msg.startsWith("/") || msg.startsWith("/msg ") || msg.startsWith("/r ") || msg.startsWith("/cc ") || msg.startsWith("/globalchat ");
	}

	private boolean evalEquations(Pattern pattern, MessageSendEvent event) {
		String msg = event.message;
		Matcher matcher = pattern.matcher(msg);
		if (matcher.find()) {
			String equation = matcher.group("equation");
			boolean transactionCommand = msg.toLowerCase().startsWith("/pay") || msg.toLowerCase().startsWith("/bank");

			// Check if equation is empty
			if (equation.isEmpty()) {
				display(Constants.ADDON_PREFIX + "§r§4⚠ §cLeere Gleichung! §4⚠§r");
				return true;
			}

			// Don't calculate if equation is "24/7"
			if (equation.equals("24/7")
				&& !(event.message.startsWith("/pay ") || event.message.startsWith("/bank ")) // Calculate 24/7 in /pay and /bank
				&& pattern != placeholderPattern) { // Calculate 24/7 if specified in placeholder
				return false;
			}

			double expResult = calculate(equation, true);
			if (Double.isNaN(expResult))
				return true;

			// Replace value
			int decPlaces = transactionCommand ? 3 : Math.min(Math.max(decimalPlaces.get(), 0), 98);
			msg = msg.substring(0, matcher.start("match")) + Constants.DECIMAL_FORMAT_98.format(new BigDecimal(expResult).setScale(decPlaces, HALF_UP)) + msg.substring(matcher.end("match"));

			// Fix symbols
			if (transactionCommand)
				msg = msg.replace(".", "").replace(',', '.').replaceAll(" 0$", " 0.001");

			// Remove the backslash from escaped placeholder letters
			msg = msg.replaceAll(escapedPlaceholderPattern, "$1");

			sendResult(msg);
			return true;
		}
		return false;
	}

	public static double calculate(String equation, boolean displayErrors) {
		equation = equation.toLowerCase();
		equation = equation.replace(",", ".");

		equation = resolveLetterZeros(equation, 'k', 3);
		equation = resolveLetterZeros(equation, 'm', 6);

		Expression exp = new Expression(equation);

		if (!exp.checkSyntax()) {
			if (displayErrors) {
				display(Constants.ADDON_PREFIX + "§r§4⚠ §cFehler beim Berechnen von \"%s\"! §4⚠§r", equation);
				display("§c" + exp.getErrorMessage().replace("\r", "").trim());
			}
			return Double.NaN;
		}

		double expResult = exp.calculate();

		// Check if result is valid
		if (Double.isInfinite(expResult)) {
			if (displayErrors)
				display(Constants.ADDON_PREFIX + "§r§4⚠ §c\"%s\" ist unendlich! §4⚠§r", equation);
			return Double.NaN;
		}

		if (Double.isNaN(expResult)) {
			if (displayErrors)
				display(Constants.ADDON_PREFIX + "§r§4⚠ §c\"%s\" ist ungültig! §4⚠§r", equation);
			return Double.NaN;
		}

		return expResult;
	}

	private static String resolveLetterZeros(String equation, char letter, int zeros) {
		StringBuilder builder = new StringBuilder(equation);
		int index;
		while ((index = builder.indexOf(String.valueOf(letter))) != -1) {

			int foundLetters = 1;
			while (builder.length() > index + foundLetters && builder.charAt(index + foundLetters) == letter)
				foundLetters++;

			builder.replace(index, index + foundLetters, " * 1" + Strings.repeat(Strings.repeat("0", zeros), foundLetters) + ")");

			final String operations = "+-*/^\\&|<>";

			while (true) {
				if (--index < 0)
					break;

				char character = builder.charAt(index);
				if (operations.contains(String.valueOf(character)))
					break;
			}
			builder.insert(index + 1, '(');
		}

		return builder.toString();
	}

	public static void sendResult(String message) {
		if (AuctionHouseCheck.isChatLocked()) {
			try {
				// Round number
				BigDecimal num = new BigDecimal(message.replace(".", "").replace(",", "."));
				message = Constants.DECIMAL_FORMAT_98.format(num.setScale(0, HALF_UP));

				// Fix formatting for GrieferGames' parser
				message = message.replace(",", "").replace(".", "");
			} catch (NumberFormatException ignored) {
				// User inputted an invalid price
			}
		}
		ChatQueue.send(message);
	}

	enum WithdrawAction implements Named {

		NONE("Nein"), SUGGEST("Vorschlagen"), SEND("Senden");

		private final String name;

		WithdrawAction(String name) {
			this.name = name;
		}

		@Override
		public String getName() {
			return name;
		}

	}
}
