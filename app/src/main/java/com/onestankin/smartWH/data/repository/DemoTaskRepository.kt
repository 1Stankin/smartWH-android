package com.onestankin.smartWH.data.repository

import com.onestankin.smartWH.data.model.WarehouseTask
import com.onestankin.smartWH.data.model.WorkMode
import kotlinx.coroutines.delay

class DemoTaskRepository : TaskRepository {
    override suspend fun getTasks(mode: WorkMode): List<WarehouseTask> {
        delay(700)
        return tasks.filter { it.mode == mode }
    }

    private val tasks = listOf(
        WarehouseTask(
            id = "1",
            number = "A-1042",
            title = "Приёмка поставки «СнабТорг»",
            zone = "Зона A · ворота 3",
            itemsCount = 24,
            status = "Ожидает",
            priority = "Высокий",
            description = "Проверить количество коробок, сверить накладную и разместить паллеты на участке временного хранения.",
            mode = WorkMode.RECEIVING,
        ),
        WarehouseTask(
            id = "2",
            number = "A-1043",
            title = "Приёмка возврата от клиента",
            zone = "Зона B · ворота 1",
            itemsCount = 8,
            status = "В работе",
            priority = "Средний",
            description = "Осмотреть возвращённый товар, зафиксировать повреждения и передать данные кладовщику.",
            mode = WorkMode.RECEIVING,
        ),
        WarehouseTask(
            id = "3",
            number = "P-2071",
            title = "Размещение паллет на стеллажах",
            zone = "Склад · ряд 4",
            itemsCount = 18,
            status = "Новое",
            priority = "Средний",
            description = "Распределить паллеты по ячейкам согласно адресному хранению и подтвердить размещение в системе.",
            mode = WorkMode.PLACEMENT,
        ),
        WarehouseTask(
            id = "4",
            number = "P-2072",
            title = "Перемещение товара в зону B",
            zone = "Зона B · ряд 2",
            itemsCount = 11,
            status = "Ожидает",
            priority = "Низкий",
            description = "Переместить товар для пополнения зоны комплектации и обновить остатки на ячейках.",
            mode = WorkMode.PLACEMENT,
        ),
        WarehouseTask(
            id = "5",
            number = "S-8821",
            title = "Отгрузка заказа «Меркурий»",
            zone = "Зона отгрузки · док 2",
            itemsCount = 12,
            status = "Срочно",
            priority = "Высокий",
            description = "Собрать заказ, проверить маркировку и передать паллету водителю до 14:00.",
            mode = WorkMode.SHIPPING,
        ),
        WarehouseTask(
            id = "6",
            number = "S-8822",
            title = "Сборка заказа для «Вектор»",
            zone = "Зона C · ряд 2",
            itemsCount = 7,
            status = "Ожидает",
            priority = "Низкий",
            description = "Подготовить товар к отгрузке, упаковать хрупкие позиции и распечатать сопроводительные документы.",
            mode = WorkMode.SHIPPING,
        ),
    )
}
