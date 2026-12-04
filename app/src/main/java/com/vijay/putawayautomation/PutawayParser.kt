package com.vijay.putawayautomation

enum class StepKind { ENTER, CLOSE }
data class PutawayStep(val kind: StepKind, val value: String = "")

data class PutawayTask(val pt: String, val bin: String, val barcodes: List<String>)

object PutawayParser {
    private val ptPattern = Regex("(?i)^PT[0-9A-Z_-]+$")
    private fun isBarcode(value: String) = Regex("(?i)^[a-z0-9.-]+/[a-z0-9._-]+(?:\\?.*)?$").matches(value) || value.startsWith("http://", true) || value.startsWith("https://", true)

    fun parse(rows: List<String>): List<PutawayStep> {
        val cells = rows.map { it.trim() }.filter { it.isNotEmpty() }
        val tasks = mutableListOf<PutawayTask>()
        var i = 0
        while (i < cells.size) {
            val pt = cells[i]
            require(ptPattern.matches(pt)) { "Expected PT number at Column A row ${i + 1}, found '$pt'." }
            i++
            require(i < cells.size && !ptPattern.matches(cells[i]) && !isBarcode(cells[i])) { "Missing opening bin name after $pt." }
            val bin = cells[i++]
            val barcodes = mutableListOf<String>()
            while (i < cells.size && cells[i] != bin && !ptPattern.matches(cells[i])) {
                val item = cells[i]
                require(isBarcode(item)) { "Unexpected value '$item' inside $pt. Expected a barcode URL or closing bin '$bin'." }
                barcodes.add(item)
                i++
            }
            require(barcodes.isNotEmpty()) { "$pt has no barcode URLs." }
            require(i < cells.size && cells[i] == bin) { "Missing closing bin '$bin' after barcode list for $pt." }
            i++
            tasks.add(PutawayTask(pt, bin, barcodes))
        }
        require(tasks.isNotEmpty()) { "No Putaway tasks found in Column A." }
        return buildList {
            tasks.forEach { task ->
                add(PutawayStep(StepKind.ENTER, task.pt))
                add(PutawayStep(StepKind.ENTER, task.bin))
                task.barcodes.forEach { add(PutawayStep(StepKind.ENTER, it)) }
                add(PutawayStep(StepKind.ENTER, task.bin))
                add(PutawayStep(StepKind.CLOSE))
            }
        }
    }
}
