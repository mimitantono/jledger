package com.company.jledger.service;

import com.company.jledger.model.Account;
import com.company.jledger.model.Amount;
import com.company.jledger.model.Currency;
import com.company.jledger.model.FailConversion;
import com.company.jledger.model.Transaction;
import com.google.common.base.Splitter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.ToString;
import lombok.extern.log4j.Log4j;

@ToString
@Log4j
@RequiredArgsConstructor
public class TransactionImporter {

  private static final String SPACE = "[\\s\\u00A0\\u202F]";
  /**
   * A number, optionally with space-separated thousands, followed by an optional currency.
   */
  private static final Pattern AMOUNT = Pattern.compile(
      "([+-]?\\d{1,3}(?:" + SPACE + "\\d{3})+(?:\\.\\d+)?|[+-]?[\\d.]+)"
          + "(?:" + SPACE + "+([^\\s\\d]\\S*))?");
  private static Splitter SPLITTER = Splitter
      .on(Pattern.compile(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)"));

  private final Currency defaultCurrency;
  private final DateTimeFormatter dateFormat;

  @Getter
  private final List<Transaction> transactions = new ArrayList<>();

  public List<FailConversion> readTransactions(List<String> lines) {
    List<FailConversion> failConversions = new ArrayList<>();
    for (int i = 0; i < lines.size(); i++) {
      try {
        transactions.add(convert(lines.get(i)));
      } catch (Exception e) {
        failConversions.add(new FailConversion(i, lines.get(i), e));
      }
    }
    return failConversions;
  }


  private Transaction convert(String s) {
    List<String> columns = SPLITTER.splitToList(s);
    LocalDate localDate = extractDate(columns.get(0));
    Account fromAccount = extractAccount(columns.get(2));
    Amount fromAmount = extractAmount(columns.get(3), defaultCurrency);
    Account toAccount = extractAccount(columns.get(4));
    Amount toAmount = fromAmount.reverse();
    if (columns.size() > 5) {
      toAmount = extractAmount(columns.get(5), fromAmount.getCurrency());
    }
    Transaction transaction = Transaction.builder()
        .date(localDate)
        .description(columns.get(1))
        .fromAccount(fromAccount)
        .toAccount(toAccount)
        .fromAmount(fromAmount)
        .toAmount(toAmount)
        .build();
    if (!transaction.isValid()) {
      throw new IllegalArgumentException("Invalid transaction");
    }
    if (transaction.isExchange()) {
      log.info("Exchange on " + localDate + " (" + transaction.getDescription() + "): "
          + transaction.describeImpliedRate());
    }
    return transaction;
  }

  private Amount extractAmount(String column, Currency fallbackCurrency) {
    Matcher matcher = AMOUNT.matcher(column.trim());
    if (!matcher.matches()) {
      throw new IllegalArgumentException("Invalid amount: " + column);
    }
    String currency = matcher.group(2);
    return Amount.builder()
        .currency(currency == null ? fallbackCurrency : new Currency(currency))
        .bigDecimal(new BigDecimal(matcher.group(1).replaceAll(SPACE, "")))
        .build();
  }

  private Account extractAccount(String column) {
    return new Account(column);
  }

  private LocalDate extractDate(String column) {
    return LocalDate.parse(column.trim(), dateFormat);
  }
}
