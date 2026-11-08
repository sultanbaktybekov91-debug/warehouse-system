package org.example.entity;

/**
 * Тип складской операции.
 */
public enum OperationType {
    RECEIPT("Поступление"),          // FR-10: приём товара от поставщика
    SHIPMENT("Отгрузка"),            // FR-11: отпуск товара со склада
    RETURN("Возврат"),               // FR-12: возврат товара на склад
    ADJUSTMENT("Изменение количества"); // FR-6: ручная корректировка остатка

    private final String label;

    OperationType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
