package com.company.jledger.model;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@EqualsAndHashCode
@RequiredArgsConstructor
public class Currency {

  private final String name;

  @Override
  public String toString() {
    return name;
  }
}
