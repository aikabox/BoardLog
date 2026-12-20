package com.example.data.local

sealed interface MatchTargetEvening {
  data class ExistingOrEnd(val eveningCode: String) : MatchTargetEvening

  data class InsertBefore(val referenceEveningCode: String) : MatchTargetEvening

  data class InsertAfter(val referenceEveningCode: String) : MatchTargetEvening
}

sealed interface MoveEveningTarget {
  val referenceEveningCode: String

  data class Before(override val referenceEveningCode: String) : MoveEveningTarget

  data class After(override val referenceEveningCode: String) : MoveEveningTarget
}

data class MatchOrderingSnapshot(
  val id: Long,
  val matchCode: String,
  val eveningCode: String,
  val eveningOrder: Int,
  val numericOrder: Int,
)

data class RenumberedMatchUpdate(
  val id: Long,
  val matchCode: String,
  val eveningCode: String,
  val eveningOrder: Int,
  val numericOrder: Int,
)

data class InsertionPlan(
  val newMatchCode: String,
  val newEveningCode: String,
  val newEveningOrder: Int,
  val newMatchOrder: Int,
  val updatesForExisting: List<RenumberedMatchUpdate>,
)

object CodeRenumberEngine {

  private fun sortedSnapshots(existing: List<MatchOrderingSnapshot>): List<MatchOrderingSnapshot> =
    existing.sortedWith(
      compareBy<MatchOrderingSnapshot> { it.eveningOrder }
        .thenBy { it.numericOrder }
        .thenBy { it.id }
    )

  private fun buildOrderedBuckets(
    sorted: List<MatchOrderingSnapshot>
  ): MutableList<Pair<String, MutableList<MatchOrderingSnapshot?>>> {
    val buckets = mutableListOf<Pair<String, MutableList<MatchOrderingSnapshot?>>>()
    val byCode = HashMap<String, MutableList<MatchOrderingSnapshot?>>()
    for (item in sorted) {
      val list =
        byCode.getOrPut(item.eveningCode) {
          val created = mutableListOf<MatchOrderingSnapshot?>()
          buckets.add(item.eveningCode to created)
          created
        }
      list.add(item)
    }
    return buckets
  }

  fun planInsertMatch(
    existing: List<MatchOrderingSnapshot>,
    target: MatchTargetEvening,
  ): InsertionPlan {
    val eveningStyle =
      CodeFormatter.detectStyle(existing.map { it.eveningCode }, defaultPrefix = "S", defaultWidth = 3)
    val matchStyle =
      CodeFormatter.detectStyle(existing.map { it.matchCode }, defaultPrefix = "P", defaultWidth = 4)

    val sorted = sortedSnapshots(existing)
    val buckets = buildOrderedBuckets(sorted)

    when (target) {
      is MatchTargetEvening.ExistingOrEnd -> {
        val bucket = buckets.firstOrNull { it.first == target.eveningCode }
        if (bucket != null) {
          bucket.second.add(null)
        } else {
          buckets.add(target.eveningCode to mutableListOf(null))
        }
      }
      is MatchTargetEvening.InsertBefore -> {
        val idx = buckets.indexOfFirst { it.first == target.referenceEveningCode }
        val insertIdx = if (idx >= 0) idx else buckets.size
        buckets.add(insertIdx, "__NEW__" to mutableListOf(null))
      }
      is MatchTargetEvening.InsertAfter -> {
        val idx = buckets.indexOfFirst { it.first == target.referenceEveningCode }
        val insertIdx = if (idx >= 0) idx + 1 else buckets.size
        buckets.add(insertIdx, "__NEW__" to mutableListOf(null))
      }
    }

    var newMatchCode = ""
    var newEveningCode = ""
    var newEveningOrder = 1
    var newMatchOrder = 1
    val updates = mutableListOf<RenumberedMatchUpdate>()

    var matchCounter = 0
    buckets.forEachIndexed { eveningIdx, (_, items) ->
      val evOrder = eveningIdx + 1
      val evCode = CodeFormatter.formatCode(eveningStyle.prefix, evOrder, eveningStyle.width)
      for (item in items) {
        matchCounter++
        val mOrder = matchCounter
        val mCode = CodeFormatter.formatCode(matchStyle.prefix, mOrder, matchStyle.width)
        if (item == null) {
          newMatchCode = mCode
          newEveningCode = evCode
          newEveningOrder = evOrder
          newMatchOrder = mOrder
        } else if (
          item.matchCode != mCode ||
            item.eveningCode != evCode ||
            item.eveningOrder != evOrder ||
            item.numericOrder != mOrder
        ) {
          updates.add(
            RenumberedMatchUpdate(
              id = item.id,
              matchCode = mCode,
              eveningCode = evCode,
              eveningOrder = evOrder,
              numericOrder = mOrder,
            )
          )
        }
      }
    }

    return InsertionPlan(
      newMatchCode = newMatchCode,
      newEveningCode = newEveningCode,
      newEveningOrder = newEveningOrder,
      newMatchOrder = newMatchOrder,
      updatesForExisting = updates,
    )
  }

  fun planDeleteMatch(
    existing: List<MatchOrderingSnapshot>,
    matchIdToDelete: Long,
  ): List<RenumberedMatchUpdate> {
    val eveningStyle =
      CodeFormatter.detectStyle(existing.map { it.eveningCode }, defaultPrefix = "S", defaultWidth = 3)
    val matchStyle =
      CodeFormatter.detectStyle(existing.map { it.matchCode }, defaultPrefix = "P", defaultWidth = 4)

    val remaining = sortedSnapshots(existing).filter { it.id != matchIdToDelete }
    val buckets = buildOrderedBuckets(remaining)
    return computeUpdatesFromBuckets(buckets, eveningStyle, matchStyle)
  }

  fun planMoveExistingMatch(
    existing: List<MatchOrderingSnapshot>,
    matchId: Long,
    targetEveningCode: String,
  ): List<RenumberedMatchUpdate> {
    val targetMatch = existing.firstOrNull { it.id == matchId } ?: return emptyList()
    if (targetMatch.eveningCode == targetEveningCode) return emptyList()

    val eveningStyle =
      CodeFormatter.detectStyle(existing.map { it.eveningCode }, defaultPrefix = "S", defaultWidth = 3)
    val matchStyle =
      CodeFormatter.detectStyle(existing.map { it.matchCode }, defaultPrefix = "P", defaultWidth = 4)

    val withoutMoved = sortedSnapshots(existing).filter { it.id != matchId }
    val buckets = buildOrderedBuckets(withoutMoved)
    val destBucket = buckets.firstOrNull { it.first == targetEveningCode }
    if (destBucket != null) {
      destBucket.second.add(targetMatch)
    } else {
      buckets.add(targetEveningCode to mutableListOf(targetMatch))
    }
    return computeUpdatesFromBuckets(buckets, eveningStyle, matchStyle)
  }

  fun planMoveEvening(
    existing: List<MatchOrderingSnapshot>,
    sourceEveningCode: String,
    target: MoveEveningTarget,
  ): List<RenumberedMatchUpdate> {
    if (sourceEveningCode == target.referenceEveningCode) return emptyList()

    val eveningStyle =
      CodeFormatter.detectStyle(existing.map { it.eveningCode }, defaultPrefix = "S", defaultWidth = 3)
    val matchStyle =
      CodeFormatter.detectStyle(existing.map { it.matchCode }, defaultPrefix = "P", defaultWidth = 4)

    val buckets = buildOrderedBuckets(sortedSnapshots(existing))
    val sourceIdx = buckets.indexOfFirst { it.first == sourceEveningCode }
    if (sourceIdx < 0) return emptyList()
    if (buckets.none { it.first == target.referenceEveningCode }) return emptyList()

    val sourceBucket = buckets.removeAt(sourceIdx)
    val refIdx = buckets.indexOfFirst { it.first == target.referenceEveningCode }
    val insertIdx =
      when (target) {
        is MoveEveningTarget.Before -> refIdx
        is MoveEveningTarget.After -> refIdx + 1
      }
    buckets.add(insertIdx, sourceBucket)
    return computeUpdatesFromBuckets(buckets, eveningStyle, matchStyle)
  }

  private fun computeUpdatesFromBuckets(
    buckets: List<Pair<String, MutableList<MatchOrderingSnapshot?>>>,
    eveningStyle: CodeStyle,
    matchStyle: CodeStyle,
  ): List<RenumberedMatchUpdate> {
    val updates = mutableListOf<RenumberedMatchUpdate>()
    var matchCounter = 0
    buckets.forEachIndexed { eveningIdx, (_, items) ->
      val evOrder = eveningIdx + 1
      val evCode = CodeFormatter.formatCode(eveningStyle.prefix, evOrder, eveningStyle.width)
      for (item in items) {
        if (item == null) continue
        matchCounter++
        val mOrder = matchCounter
        val mCode = CodeFormatter.formatCode(matchStyle.prefix, mOrder, matchStyle.width)
        if (
          item.matchCode != mCode ||
            item.eveningCode != evCode ||
            item.eveningOrder != evOrder ||
            item.numericOrder != mOrder
        ) {
          updates.add(
            RenumberedMatchUpdate(
              id = item.id,
              matchCode = mCode,
              eveningCode = evCode,
              eveningOrder = evOrder,
              numericOrder = mOrder,
            )
          )
        }
      }
    }
    return updates
  }
}
