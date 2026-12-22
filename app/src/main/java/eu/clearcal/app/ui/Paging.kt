package eu.clearcal.app.ui

import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter

/**
 * A pager that follows [page] and reports the pages the user swipes to. A new [jump] brings it to [page] in any case,
 * also while a swipe away from it is still rolling out.
 * It is not saved: the selected day is the only truth, and a restored page could contradict it.
 */
@Composable
fun rememberFollowingPager(page: Int, pageCount: Int, jump: Int, onSwipedTo: (Int) -> Unit): PagerState {
    val pager = remember { PagerState(page) { pageCount } }
    // The page both sides last agreed on. Without it, a quick second swipe would be pulled back to the first page.
    var agreed by remember { mutableIntStateOf(page) }
    var lastJump by remember { mutableIntStateOf(jump) }
    val wanted by rememberUpdatedState(page)
    val report by rememberUpdatedState(onSwipedTo)
    LaunchedEffect(pager, page, jump) {
        if (page != agreed || jump != lastJump) {
            agreed = page
            lastJump = jump
            pager.animateScrollToPage(page)
        }
    }
    LaunchedEffect(pager) {
        snapshotFlow { pager.isScrollInProgress to pager.settledPage }.drop(1).filter { (scrolling, _) -> !scrolling }
            .collect { (_, settled) ->
                agreed = settled
                if (settled != wanted) report(settled)
            }
    }
    return pager
}
