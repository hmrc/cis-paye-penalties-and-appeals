/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package uk.gov.hmrc.cispayepenaltiesandappeals.xml

import org.scalatest.matchers.must.Matchers
import org.scalatest.wordspec.AnyWordSpec

import java.time.{Instant, LocalDate}
import scala.xml.{NodeSeq, Text}

class XmlEncoderSpec extends AnyWordSpec with Matchers {

  "encode" should {

    "String encodes as a single Text node" in {
      XmlEncoder[String].encode("hello") mustBe Text("hello")
    }

    "LocalDate encodes in ISO yyyy-MM-dd format" in {
      XmlEncoder[LocalDate].encode(LocalDate.of(2026, 7, 1)) mustBe Text("2026-07-01")
    }

    "Instant encodes in ISO-8601 dateTime format" in {
      XmlEncoder[Instant].encode(Instant.parse("2026-09-03T10:15:00Z")) mustBe Text("2026-09-03T10:15:00Z")
    }
  }

  "field" should {

    "wrap the encoded value in a single labelled element" in {
      val elem = XmlEncoder.field("SessionID")("session-123")

      elem.label mustBe "SessionID"
      elem.text mustBe "session-123"
    }

    "format via the type's encoder before wrapping" in {
      val elem = XmlEncoder.field("ExcuseDate")(LocalDate.of(2025, 1, 1))

      elem.label mustBe "ExcuseDate"
      elem.text mustBe "2025-01-01"
    }
  }

  "one" should {

    "wrap already-composed children under a single parent element" in {
      val children: NodeSeq =
        XmlEncoder.field("Appellant")("Contractor") ++
          XmlEncoder.field("AppealReasonCode")("18")

      val appeal = XmlEncoder.one("Appeal")(children)

      appeal.label mustBe "Appeal"
      (appeal \ "Appellant").text mustBe "Contractor"
      (appeal \ "AppealReasonCode").text mustBe "18"
    }

    "attach unprefixed attributes when provided" in {
      val element = XmlEncoder.one(
        label = "Default",
        attributes = Seq(
          "UniqueID" -> "123456789",
          "PenaltyType" -> "C"
        )
      )(XmlEncoder.field("Appellant")("Contractor"))

      element.label mustBe "Default"
      (element \ "@UniqueID").text mustBe "123456789"
      (element \ "@PenaltyType").text mustBe "C"
      (element \ "Appellant").text mustBe "Contractor"
    }

    "attach a default xmlns namespace when provided" in {
      val element = XmlEncoder.one(
        label = "CISPenaltyAppeal",
        namespace = Some("http://testNamespace.co.uk")
      )(NodeSeq.Empty)

      element.label mustBe "CISPenaltyAppeal"
      element.namespace mustBe "http://testNamespace.co.uk"
    }
  }
}
