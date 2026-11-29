package com.voyagecraft.packageservice.dto;

import java.util.List;

import com.voyagecraft.packageservice.entity.TravelPackage;

/** A package match with transparent reasons a traveler may find it useful. */
public record TravelRecommendation(TravelPackage travelPackage, int matchScore, List<String> reasons) {
}
