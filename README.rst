Simple SOAP client
##################

Simple, lightweight SOAP client implemented in Java.

|mc| |ci| |codecov| |CodeQL|

-----

.. contents::

.. section-numbering::

Features
========

* **Send SOAP requests** - Sends a SOAP request XML and returns the response as string
* **Basic XML utilities** - Basic XML parsing included to parse the response and extract values
* **Simple and lightweight** - No dependencies needed, uses Java's HttpURLConnection to handle HTTP, and org.w3c.dom, org.xml.sax and javax.xml packages to handle XML parsing

Usage
=====

.. code-block:: java

    // Create a client for a specific SOAP operation
    SimpleSoapClient client = new SimpleSoapClientImpl("http://www.dneonline.com/calculator", "http://tempuri.org",
            "Add");

    // Send a request XML file (the service you wish to use should provide a service description where you can get
    // a template XML, and fill the parameters you need), and get the response XML as string:
    String response = client.sendSoapRequest(new File("src/test/resources/requestExample.xml"));

    // Use the provided XmlUtilities to parse the response string and get the text value of a field
    String textContent = XmlUtilities.getTextContentOfXmlElement(XmlUtilities.xmlStringToDocument(response),
            "AddResult")

Building
========

Use maven to build the project locally.

Meta
====

Authors
-------

`yevgenykuz <https://github.com/yevgenykuz>`_

License
-------

`MIT License <https://github.com/yevgenykuz//simple-soap-client/blob/master/LICENSE>`_

Release instructions
--------------------

Releases are built, signed and uploaded locally to Maven Central via the
`Central Publisher Portal <https://central.sonatype.com>`_, using the ``central-release`` profile.

One-time setup:

* Generate a user token at `central.sonatype.com/usertoken <https://central.sonatype.com/usertoken>`_.
* Optionally, encrypt the token password with ``mvn --encrypt-password``
  (needs a master password in ``~/.m2/settings-security.xml``, created with ``mvn --encrypt-master-password``).
* Find the GPG key ID with ``gpg --list-keys --keyid-format LONG`` (``pub rsa4096/<GPG_KEY_ID>``).
* Configure ``~/.m2/settings.xml``:

.. code-block:: xml

    <?xml version="1.0" encoding="UTF-8"?>
    <settings xmlns="http://maven.apache.org/SETTINGS/1.0.0"
      xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
      xsi:schemaLocation="http://maven.apache.org/SETTINGS/1.0.0 https://maven.apache.org/xsd/settings-1.0.0.xsd">
      <servers>
        <server>
          <id>central</id>
          <username>PORTAL_TOKEN_USERNAME</username>
          <password>PORTAL_TOKEN_PASSWORD</password>
        </server>
      </servers>
      <profiles>
        <profile>
          <id>central-release</id>
          <activation>
            <activeByDefault>false</activeByDefault>
          </activation>
          <properties>
            <gpg.keyname>GPG_KEY_ID</gpg.keyname>
          </properties>
        </profile>
      </profiles>
    </settings>

Each release:

* Remove ``-SNAPSHOT`` from the version, commit, and tag (``vX.Y.Z``).
* Run ``mvn -Pcentral-release clean deploy``. It builds, signs and uploads the bundle, then waits until the portal
  has validated it. gpg-agent asks for the GPG key passphrase when signing, unless it is still cached; the passphrase
  is not stored in any file.
* Check the deployment at `central.sonatype.com/publishing/deployments <https://central.sonatype.com/publishing/deployments>`_
  and press "Publish". It can take a while until the version shows up on Maven Central. If something is wrong,
  press "Drop" instead, fix it and deploy again.
* Push the commit and the tag, bump the version and add ``-SNAPSHOT``, commit and push.
* Create a new release in GitHub from the tag.

-----

.. |mc| image:: https://img.shields.io/maven-central/v/com.yevgenyk.simplesoapclient/simple-soap-client.svg?label=Maven%20Central
    :target: https://search.maven.org/search?q=g:%22com.yevgenyk.simplesoapclient%22%20AND%20a:%22simple-soap-client%22
    :alt: Maven Central

.. |ci| image:: https://github.com/yevgenykuz/simple-soap-client/workflows/CI/badge.svg
    :target: https://github.com/yevgenykuz/simple-soap-client/actions?query=workflow%3ACI
    :alt: CI

.. |codecov| image:: https://codecov.io/gh/yevgenykuz/simple-soap-client/branch/master/graph/badge.svg
    :target: https://codecov.io/gh/yevgenykuz/simple-soap-client/branch/master
    :alt: Test coverage

.. |CodeQL| image:: https://github.com/yevgenykuz/simple-soap-client/workflows/CodeQL/badge.svg
    :target: https://github.com/yevgenykuz/simple-soap-client/actions?query=workflow%3ACodeQL
    :alt: CodeQL
