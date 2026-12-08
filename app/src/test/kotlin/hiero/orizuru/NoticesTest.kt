package hiero.orizuru

import org.junit.Assert.assertEquals
import org.junit.Test

class NoticesTest {
    private fun one(group: String, summary: Boolean = false, clearable: Boolean = true, hidden: Boolean = false) = Notice(group, summary, clearable, hidden)

    @Test fun groupCountsItsNotificationsOnly() = assertEquals(2, Notices.count(listOf(one("chat", summary = true), one("chat"), one("chat"))))
    @Test fun lonelySummaryCounts() = assertEquals(1, Notices.count(listOf(one("mail", summary = true))))
    @Test fun lastingAndMinimalOnesDont() = assertEquals(1, Notices.count(listOf(one("a"), one("b", clearable = false), one("c", hidden = true))))
    @Test fun summaryOfLastingOnesCounts() = assertEquals(1, Notices.count(listOf(one("a", summary = true), one("a", clearable = false))))
    @Test fun nothing() = assertEquals(0, Notices.count(emptyList()))
    @Test fun texts() = assertEquals(listOf("", "", "1", "99", "99+"), listOf(null, 0, 1, 99, 100).map(Notices::text))
}
