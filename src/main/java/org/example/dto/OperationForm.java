package org.example.dto;

import lombok.Getter;
import lombok.Setter;

/**
 * Данные формы оформления поступления, отгрузки или возврата.
 */
@Getter
@Setter
public class OperationForm {
    private Long productId;
    private Long supplierId;
    private Integer quantity;
    private String comment;
}
