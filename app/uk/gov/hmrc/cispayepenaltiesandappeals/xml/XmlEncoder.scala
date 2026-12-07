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

import java.time.{Instant, LocalDate}
import scala.xml.*

trait XmlEncoder[A]:
  def encode(value: A): NodeSeq

object XmlEncoder {

  def apply[A](using enc: XmlEncoder[A]): XmlEncoder[A] = enc

  def one(
           label: String,
           namespace: Option[String] = None,
           attributes: Seq[(String, String)] = Seq.empty
         )(children: NodeSeq): Elem = {
    val scope = namespace.fold(TopScope)(ns => NamespaceBinding(null, ns, TopScope))
    val metaData: MetaData = attributes.foldRight[MetaData](Null) { case ((k, v), acc) =>
      new UnprefixedAttribute(k, v, acc)
    }
    Elem(null, label, metaData, scope, minimizeEmpty = true, children*)
  }

  def field[A](label: String)(value: A)(using enc: XmlEncoder[A]): Elem =
    one(label)(enc.encode(value))

  given XmlEncoder[String] = Text(_)
  given XmlEncoder[LocalDate] = value => Text(value.toString)
  given XmlEncoder[Instant] = value => Text(value.toString)

  def optionalField[A](label: String)(value: Option[A])(using enc: XmlEncoder[A]): NodeSeq =
    value.fold(NodeSeq.Empty)(field(label))
}
