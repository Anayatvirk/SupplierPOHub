package com.pohub;

import java.util.ArrayList;
import java.util.List;

/** A supplier with a unique ID, contact information and product categories. */
public class Supplier {
    private final String supplierId;
    private final String name;
    private final String email;
    private final String phone;
    private final List<String> categories = new ArrayList<>();

    public Supplier(String supplierId, String name, String email, String phone, List<String> categories) {
        this.supplierId = supplierId;
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.categories.addAll(categories);
    }

    public String getSupplierId() {
        return supplierId;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public List<String> getCategories() {
        return new ArrayList<>(categories);
    }

    public String getCategoriesText() {
        return String.join(", ", categories);
    }

    /** Two suppliers are the same when their IDs are equal. */
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Supplier)) {
            return false;
        }
        return supplierId.equals(((Supplier) o).supplierId);
    }

    @Override
    public int hashCode() {
        return supplierId.hashCode();
    }

    @Override
    public String toString() {
        return supplierId + " - " + name;
    }
}
