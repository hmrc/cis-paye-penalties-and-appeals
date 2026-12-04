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

import play.api.Logging
import uk.gov.hmrc.cispayepenaltiesandappeals.config.AppConfig

import java.io.StringReader
import javax.inject.{Inject, Singleton}
import javax.xml.XMLConstants
import javax.xml.transform.Source
import javax.xml.transform.stream.StreamSource
import javax.xml.validation.{Schema, SchemaFactory}
import scala.util.{Failure, Success, Try}
import scala.xml.Elem

/** Checks ChRIS envelopes against their form's XSD before they are sent. Schemas are compiled when this is constructed.
 * The config key chrisXsdValidation in application.conf defines which forms are validated. A form whose XSD
 * is missing or broken logs a warning at startup and the request is sent without validation to ChRIS.
 *
 * XSDs live in conf/schemas.
 */
@Singleton
class ChrisXmlValidator @Inject() (appConfig: AppConfig) extends Logging {

  private val schemas: Map[String, Schema] =
    appConfig.chrisFormXsds.flatMap { case (form, xsd) =>
      Try(load(xsd)) match {
        case Success(schema) => Some(form -> schema)
        case Failure(e)      =>
          logger.warn(
            s"XSD validation is OFF for $form: could not load conf/schemas/$xsd, so $form submissions " +
              s"will be sent to ChRIS unchecked. Cause: ${e.getMessage}"
          )
          None
      }
    }

  def validate(form: String, envelope: Elem): Either[InvalidXml, Elem] =
    schemas.get(form).fold(Right(envelope)) { schema =>
      Try(schema.newValidator().validate(new StreamSource(new StringReader(envelope.toString)))).toEither
        .map(_ => envelope)
        .left
        .map { err =>
          logger.warn(s"XSD validation failed for $form: ${err.getMessage}")
          InvalidXml(form, err.getMessage)
        }
    }

  private def load(formXsd: String): Schema =
    SchemaFactory
      .newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI)
      .newSchema(Array(source("iforms-envelope.xsd"), source(formXsd)))

  private def source(file: String): Source =
    Option(getClass.getResource(s"/schemas/$file"))
      .map(url => new StreamSource(url.toExternalForm))
      .getOrElse(throw new IllegalStateException(s"XSD not found on the classpath: conf/schemas/$file"))
}

final case class InvalidXml(form: String, reason: String = "")
  extends RuntimeException(s"$form envelope failed to validate against the XSD: $reason")
