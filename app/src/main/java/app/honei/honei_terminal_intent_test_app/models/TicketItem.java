package app.honei.honei_terminal_intent_test_app.models;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

public class TicketItem {
    private String id;
    private int units;
    private String name;
    private double unitPrice;
    private double price;
    private List<ModifierDef> modifiers = new ArrayList<>();
    private int totalParts = 1;
    private final Set<Integer> paidParts = new TreeSet<>();

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public int getUnits() {
        return units;
    }

    public void setUnits(int units) {
        this.units = units;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public double getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(double unitPrice) {
        this.unitPrice = unitPrice;
    }

    public double getPrice() {
        return price;
    }

    public void setPrice(double price) {
        this.price = price;
    }

    public List<ModifierDef> getModifiers() {
        return modifiers;
    }

    public void setModifiers(List<ModifierDef> modifiers) {
        this.modifiers = modifiers;
    }

    public int getTotalParts() {
        return totalParts;
    }

    public void setTotalParts(int totalParts) {
        this.totalParts = totalParts;
    }

    /** 0-based parts already paid when the item was divided in honei Terminal. */
    public Set<Integer> getPaidParts() {
        return paidParts;
    }
}
