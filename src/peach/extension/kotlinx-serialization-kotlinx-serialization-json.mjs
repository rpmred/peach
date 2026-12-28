import {
  EmptySerializersModule991ju6pz9b79 as EmptySerializersModule,
  Decoder23nde051s631g as Decoder,
  CompositeDecoder2tzm7wpwkr0og as CompositeDecoder,
  serializer1x79l67jvwntn as serializer,
  InlinePrimitiveDescriptor3i6ccn1a4fw94 as InlinePrimitiveDescriptor,
  MapSerializer11kmegt3g5c1g as MapSerializer,
  SerialDescriptor2pelqekb5ic3a as SerialDescriptor,
  KSerializerzf77vz1967fq as KSerializer,
  SEALED_getInstance15u0wl5f5h4qk as SEALED_getInstance,
  buildSerialDescriptor2873qmkp8r2ib as buildSerialDescriptor,
  STRING_getInstance2gbamclnmtzqa as STRING_getInstance,
  ListSerializer1hxuk9dx5n9du as ListSerializer,
  ENUM_getInstance3doea03ve3rgg as ENUM_getInstance,
  PrimitiveSerialDescriptor3egfp53lutxj2 as PrimitiveSerialDescriptor,
  get_isNullable36pbikm8xb7bz as get_isNullable,
  get_isInline5x26qrhi9qs6 as get_isInline,
  get_annotationshjxdbdcl8kmv as get_annotations,
  ElementMarker33ojvsajwmzts as ElementMarker,
  SerializationExceptioneqrdve3ts2n9 as SerializationException,
  SerializationException_init_$Init$2mbwpyyvgkydo as SerializationException_init_$Init$,
  CLASS_getInstance1ss90e870vddp as CLASS_getInstance,
  LIST_getInstance3iji3zetpdcxm as LIST_getInstance,
  AbstractDecoder35guh02ubh2hm as AbstractDecoder,
  AbstractPolymorphicSerializer1ccxwp48nfy58 as AbstractPolymorphicSerializer,
  DeserializationStrategy1z3z5pj9f7zc8 as DeserializationStrategy,
  findPolymorphicSerializer1nm87hvemahcj as findPolymorphicSerializer,
  MissingFieldException24tqif29emcmi as MissingFieldException,
  serializer3ikrxnm8b29d6 as serializer_0,
  serializer2lw83vwvpnyms as serializer_1,
  serializer36584sjyg5661 as serializer_2,
  serializer1q7c5q67ysppr as serializer_3,
  NamedValueDecoderzk26ztf92xbq as NamedValueDecoder,
  PolymorphicKindla9gurooefwb as PolymorphicKind,
  PrimitiveKindndgbuh6is7ze as PrimitiveKind,
  MAP_getInstance2l4ulrz8ljw5i as MAP_getInstance,
  jsonCachedSerialNameslxufy2gu43jt as jsonCachedSerialNames,
  getContextualDescriptor2n1gf3b895yb8 as getContextualDescriptor,
  CONTEXTUAL_getInstance40twmib99zqv as CONTEXTUAL_getInstance,
} from './kotlinx-serialization-kotlinx-serialization-core.mjs';
import {
  protoOf180f3jzyo7rfj as protoOf,
  initMetadataForObject1cxne3s9w65el as initMetadataForObject,
  VOID7hggqo3abtya as VOID,
  initMetadataForClassbxx6q50dy2s7 as initMetadataForClass,
  toString30pk9tzaqopn as toString,
  Unit_instance104q5opgivhr8 as Unit_instance,
  Enum3alwj03lh1n41 as Enum,
  initMetadataForInterface1egvbzx539z91 as initMetadataForInterface,
  initMetadataForCompanion1wyw17z38v6ac as initMetadataForCompanion,
  StringBuilder_init_$Create$2mwec1027v00x as StringBuilder_init_$Create$,
  _Char___init__impl__6a9atx281r2pd9o601g as _Char___init__impl__6a9atx,
  equals2au1ep9vhcato as equals,
  hashCodeq5arwsb9dgti as hashCode,
  joinToString1cxrrlmo0chqs as joinToString,
  THROW_CCE2g6jy02ryeudk as THROW_CCE,
  KtMap140uvy3s5zad8 as KtMap,
  KtList3hktaavzmj137 as KtList,
  numberRangeToNumber25vse2rgp6rs8 as numberRangeToNumber,
  ClosedRangehokgr73im9z3 as ClosedRange,
  isInterface3d6p8outrmvmk as isInterface,
  contains2c50nlxg7en7o as contains,
  toDoubleOrNullkxwozihadygj as toDoubleOrNull,
  toString1pkumu07cwy4m as toString_0,
  IllegalArgumentException_init_$Create$310sysrobvll9 as IllegalArgumentException_init_$Create$,
  getKClassFromExpression3vpejubogshaw as getKClassFromExpression,
  getBooleanHashCode1bbj3u6b3v0a7 as getBooleanHashCode,
  getStringHashCode26igk1bx568vk as getStringHashCode,
  NumberFormatException_init_$Create$kedeltz3bzwr as NumberFormatException_init_$Create$,
  toDouble1kn912gjoizjp as toDouble,
  StringCompanionObject_instance2odz3s3zbrixa as StringCompanionObject_instance,
  LinkedHashMap_init_$Create$1p3p95clvi93w as LinkedHashMap_init_$Create$,
  ArrayList_init_$Create$2qnngtk1et9r9 as ArrayList_init_$Create$,
  IllegalStateException_init_$Create$3ib9qa3pip8n4 as IllegalStateException_init_$Create$,
  lazy2hsh8ze7j6ikd as lazy,
  KProperty1ca4yb4wlo496 as KProperty1,
  getPropertyCallableRef1ajb9in178r5r as getPropertyCallableRef,
  captureStack1fzi4aczwc4hg as captureStack,
  charSequenceLength3278n89t01tmv as charSequenceLength,
  charSequenceSubSequence1iwpdba8s3jc7 as charSequenceSubSequence,
  coerceAtLeast2bkz8m9ik7hep as coerceAtLeast,
  coerceAtMost322komnqp70ag as coerceAtMost,
  singleOrNullrknfaxokm1sl as singleOrNull,
  emptyMapr06gerzljqtm as emptyMap,
  getValue48kllevslyh6 as getValue,
  copyOf2ng0t8oizk6it as copyOf,
  copyOf3rutauicler23 as copyOf_0,
  DeepRecursiveFunction3r49v8igsve1g as DeepRecursiveFunction,
  invoke246lvi6tzooz1 as invoke,
  CoroutineImpl2sn3kjnwmfr10 as CoroutineImpl,
  DeepRecursiveScope1pqaydvh4vdcu as DeepRecursiveScope,
  Unitkvevlwgzwiuc as Unit,
  get_COROUTINE_SUSPENDED3ujt3p13qm4iy as get_COROUTINE_SUSPENDED,
  initMetadataForLambda3af3he42mmnh as initMetadataForLambda,
  initMetadataForCoroutine1i7lbatuf5bnt as initMetadataForCoroutine,
  getKClass1s3j9wy1cofik as getKClass,
  ensureNotNull1e947j3ixpazm as ensureNotNull,
  substringBefore3n7kj60w69hju as substringBefore,
  removeSuffix3d61x5lsuvuho as removeSuffix,
  substringAfter1hku067gwr5ve as substringAfter,
  contains3ue2qo8xhmpf1 as contains_0,
  plus17rl43at52ays as plus,
  toLongw1zpgk99d84b as toLong,
  IllegalArgumentException2asla15b5jaob as IllegalArgumentException,
  isFinite1tx0gn65nl9tj as isFinite,
  isFinite2t9l5a275mxm6 as isFinite_0,
  charSequenceGet1vxk1y5n17t1z as charSequenceGet,
  toUInt21lx0mz8wkp7c as toUInt,
  _UInt___get_data__impl__f0vqqw9xdox7iecbly as _UInt___get_data__impl__f0vqqw,
  toULong266mnyksbttkw as toULong,
  _ULong___get_data__impl__fggpzb1jl4xe0gulani as _ULong___get_data__impl__fggpzb,
  toUByteh6p4wmqswkrs as toUByte,
  _UByte___get_data__impl__jof9qrfj1ch8mjizvj as _UByte___get_data__impl__jof9qr,
  toUShort7yqspfnhrot4 as toUShort,
  _UShort___get_data__impl__g02459z5yfs6z0kj0 as _UShort___get_data__impl__g0245,
  Companion_getInstance1z323tr26bmxd as Companion_getInstance,
  Companion_getInstance1poxudqc1ru3p as Companion_getInstance_0,
  Companion_getInstance374brtr06v94p as Companion_getInstance_1,
  Companion_getInstanceojp2cj59jqir as Companion_getInstance_2,
  setOf45ia9pnfhe90 as setOf,
  Char__toInt_impl_vasixd2xlaiz5u3itpv as Char__toInt_impl_vasixd,
  numberToChar93r9buh19yek as numberToChar,
  equals2v6cggk171b6e as equals_0,
  toString35i91qxh73cps as toString_1,
  toByte4i43936u611k as toByte,
  startsWith26w8qjqapeeq6 as startsWith,
  toShort36kaw0zjdq3ex as toShort,
  single29ec4rh52687r as single,
  Char19o2r8palgjof as Char,
  emptySetcxexqki71qfa as emptySet,
  plus1ogy4liedzq5j as plus_0,
  toInt2q8uldh7sc951 as toInt,
  toList3jhuyej2anx2q as toList,
  noWhenBranchMatchedException2a6r7ubxgky5j as noWhenBranchMatchedException,
  last1vo29oleiqj36 as last,
  removeLast3759euu1xvfa3 as removeLast,
  lastIndexOf2d52xhix5ymjr as lastIndexOf,
  Long2qws0ah9gnpki as Long,
  Char__minus_impl_a2frrhem8aw2sny2of as Char__minus_impl_a2frrh,
  numberToLong1a4cndvg6c52s as numberToLong,
  charArray2ujmm1qusno00 as charArray,
  indexOfwa4w6635jewi as indexOf,
  indexOf1xbs558u7wr52 as indexOf_0,
  HashMap_init_$Create$3k4af1a3fibv9 as HashMap_init_$Create$,
} from './kotlin-kotlin-stdlib.mjs';
//region block: imports
var imul = Math.imul;
//endregion
//region block: pre-declaration
initMetadataForClass(Json, 'Json');
initMetadataForObject(Default, 'Default', VOID, Json);
initMetadataForClass(JsonClassDiscriminator, 'JsonClassDiscriminator');
initMetadataForClass(JsonNames, 'JsonNames');
initMetadataForClass(JsonConfiguration, 'JsonConfiguration');
initMetadataForClass(ClassDiscriminatorMode, 'ClassDiscriminatorMode', VOID, Enum);
initMetadataForInterface(JsonDecoder, 'JsonDecoder', VOID, VOID, [Decoder, CompositeDecoder]);
initMetadataForCompanion(Companion);
initMetadataForClass(JsonElement, 'JsonElement', VOID, VOID, VOID, VOID, VOID, {0: JsonElementSerializer_getInstance});
initMetadataForClass(JsonObject, 'JsonObject', VOID, JsonElement, [JsonElement, KtMap], VOID, VOID, {0: JsonObjectSerializer_getInstance});
initMetadataForCompanion(Companion_0);
initMetadataForCompanion(Companion_1);
initMetadataForClass(JsonPrimitive, 'JsonPrimitive', VOID, JsonElement, VOID, VOID, VOID, {0: JsonPrimitiveSerializer_getInstance});
initMetadataForCompanion(Companion_2);
initMetadataForClass(JsonArray, 'JsonArray', VOID, JsonElement, [JsonElement, KtList], VOID, VOID, {0: JsonArraySerializer_getInstance});
initMetadataForObject(JsonNull, 'JsonNull', VOID, JsonPrimitive, VOID, VOID, VOID, {0: JsonNullSerializer_getInstance});
initMetadataForClass(JsonLiteral, 'JsonLiteral', VOID, JsonPrimitive);
initMetadataForClass(JsonObjectBuilder, 'JsonObjectBuilder');
initMetadataForClass(JsonArrayBuilder, 'JsonArrayBuilder');
initMetadataForObject(JsonObjectDescriptor, 'JsonObjectDescriptor', VOID, VOID, [SerialDescriptor]);
initMetadataForObject(JsonObjectSerializer, 'JsonObjectSerializer', VOID, VOID, [KSerializer]);
initMetadataForObject(JsonElementSerializer, 'JsonElementSerializer', VOID, VOID, [KSerializer]);
initMetadataForObject(JsonPrimitiveSerializer, 'JsonPrimitiveSerializer', VOID, VOID, [KSerializer]);
initMetadataForObject(JsonArrayDescriptor, 'JsonArrayDescriptor', VOID, VOID, [SerialDescriptor]);
initMetadataForObject(JsonArraySerializer, 'JsonArraySerializer', VOID, VOID, [KSerializer]);
initMetadataForObject(JsonNullSerializer, 'JsonNullSerializer', VOID, VOID, [KSerializer]);
initMetadataForObject(JsonLiteralSerializer, 'JsonLiteralSerializer', VOID, VOID, [KSerializer]);
initMetadataForClass(defer$1, VOID, VOID, VOID, [SerialDescriptor]);
initMetadataForClass(JsonElementMarker, 'JsonElementMarker');
initMetadataForClass(JsonException, 'JsonException', VOID, SerializationException);
initMetadataForClass(JsonDecodingException, 'JsonDecodingException', VOID, JsonException);
initMetadataForClass(JsonEncodingException, 'JsonEncodingException', VOID, JsonException);
initMetadataForObject(Tombstone, 'Tombstone');
initMetadataForClass(JsonPath, 'JsonPath', JsonPath);
initMetadataForLambda(JsonTreeReader$readDeepRecursive$slambda, CoroutineImpl, VOID, [2]);
initMetadataForCoroutine($readObjectCOROUTINE$0, CoroutineImpl);
initMetadataForClass(JsonTreeReader, 'JsonTreeReader', VOID, VOID, VOID, [0]);
initMetadataForClass(Key, 'Key', Key);
initMetadataForClass(DescriptorSchemaCache, 'DescriptorSchemaCache', DescriptorSchemaCache);
initMetadataForClass(DiscriminatorHolder, 'DiscriminatorHolder');
initMetadataForClass(StreamingJsonDecoder, 'StreamingJsonDecoder', VOID, AbstractDecoder, [JsonDecoder, AbstractDecoder]);
initMetadataForClass(JsonDecoderForUnsignedTypes, 'JsonDecoderForUnsignedTypes', VOID, AbstractDecoder);
initMetadataForClass(AbstractJsonTreeDecoder, 'AbstractJsonTreeDecoder', VOID, NamedValueDecoder, [NamedValueDecoder, JsonDecoder]);
initMetadataForClass(JsonTreeDecoder, 'JsonTreeDecoder', VOID, AbstractJsonTreeDecoder);
initMetadataForClass(JsonTreeListDecoder, 'JsonTreeListDecoder', VOID, AbstractJsonTreeDecoder);
initMetadataForClass(JsonPrimitiveDecoder, 'JsonPrimitiveDecoder', VOID, AbstractJsonTreeDecoder);
initMetadataForClass(JsonTreeMapDecoder, 'JsonTreeMapDecoder', VOID, JsonTreeDecoder);
initMetadataForClass(WriteMode, 'WriteMode', VOID, Enum);
initMetadataForClass(AbstractJsonLexer, 'AbstractJsonLexer');
initMetadataForObject(CharMappings, 'CharMappings');
initMetadataForClass(StringJsonLexer, 'StringJsonLexer', VOID, AbstractJsonLexer);
initMetadataForClass(StringJsonLexerWithComments, 'StringJsonLexerWithComments', VOID, StringJsonLexer);
//endregion
function Default() {
  Default_instance = this;
  Json.call(this, new JsonConfiguration(), EmptySerializersModule());
}
var Default_instance;
function Default_getInstance() {
  if (Default_instance == null)
    new Default();
  return Default_instance;
}
function Json(configuration, serializersModule) {
  Default_getInstance();
  this.zt_1 = configuration;
  this.au_1 = serializersModule;
  this.bu_1 = new DescriptorSchemaCache();
}
protoOf(Json).lk = function () {
  return this.au_1;
};
protoOf(Json).cu = function (deserializer, string) {
  var lexer = StringJsonLexer_0(this, string);
  var input = new StreamingJsonDecoder(this, WriteMode_OBJ_getInstance(), lexer, deserializer.qh(), null);
  var result = input.xj(deserializer);
  lexer.qu();
  return result;
};
protoOf(Json).du = function (string) {
  return this.cu(JsonElementSerializer_getInstance(), string);
};
function JsonClassDiscriminator() {
}
function JsonNames() {
}
function JsonConfiguration(encodeDefaults, ignoreUnknownKeys, isLenient, allowStructuredMapKeys, prettyPrint, explicitNulls, prettyPrintIndent, coerceInputValues, useArrayPolymorphism, classDiscriminator, allowSpecialFloatingPointValues, useAlternativeNames, namingStrategy, decodeEnumsCaseInsensitive, allowTrailingComma, allowComments, classDiscriminatorMode) {
  encodeDefaults = encodeDefaults === VOID ? false : encodeDefaults;
  ignoreUnknownKeys = ignoreUnknownKeys === VOID ? false : ignoreUnknownKeys;
  isLenient = isLenient === VOID ? false : isLenient;
  allowStructuredMapKeys = allowStructuredMapKeys === VOID ? false : allowStructuredMapKeys;
  prettyPrint = prettyPrint === VOID ? false : prettyPrint;
  explicitNulls = explicitNulls === VOID ? true : explicitNulls;
  prettyPrintIndent = prettyPrintIndent === VOID ? '    ' : prettyPrintIndent;
  coerceInputValues = coerceInputValues === VOID ? false : coerceInputValues;
  useArrayPolymorphism = useArrayPolymorphism === VOID ? false : useArrayPolymorphism;
  classDiscriminator = classDiscriminator === VOID ? 'type' : classDiscriminator;
  allowSpecialFloatingPointValues = allowSpecialFloatingPointValues === VOID ? false : allowSpecialFloatingPointValues;
  useAlternativeNames = useAlternativeNames === VOID ? true : useAlternativeNames;
  namingStrategy = namingStrategy === VOID ? null : namingStrategy;
  decodeEnumsCaseInsensitive = decodeEnumsCaseInsensitive === VOID ? false : decodeEnumsCaseInsensitive;
  allowTrailingComma = allowTrailingComma === VOID ? false : allowTrailingComma;
  allowComments = allowComments === VOID ? false : allowComments;
  classDiscriminatorMode = classDiscriminatorMode === VOID ? ClassDiscriminatorMode_POLYMORPHIC_getInstance() : classDiscriminatorMode;
  this.ru_1 = encodeDefaults;
  this.su_1 = ignoreUnknownKeys;
  this.tu_1 = isLenient;
  this.uu_1 = allowStructuredMapKeys;
  this.vu_1 = prettyPrint;
  this.wu_1 = explicitNulls;
  this.xu_1 = prettyPrintIndent;
  this.yu_1 = coerceInputValues;
  this.zu_1 = useArrayPolymorphism;
  this.av_1 = classDiscriminator;
  this.bv_1 = allowSpecialFloatingPointValues;
  this.cv_1 = useAlternativeNames;
  this.dv_1 = namingStrategy;
  this.ev_1 = decodeEnumsCaseInsensitive;
  this.fv_1 = allowTrailingComma;
  this.gv_1 = allowComments;
  this.hv_1 = classDiscriminatorMode;
}
protoOf(JsonConfiguration).toString = function () {
  return 'JsonConfiguration(encodeDefaults=' + this.ru_1 + ', ignoreUnknownKeys=' + this.su_1 + ', isLenient=' + this.tu_1 + ', ' + ('allowStructuredMapKeys=' + this.uu_1 + ', prettyPrint=' + this.vu_1 + ', explicitNulls=' + this.wu_1 + ', ') + ("prettyPrintIndent='" + this.xu_1 + "', coerceInputValues=" + this.yu_1 + ', useArrayPolymorphism=' + this.zu_1 + ', ') + ("classDiscriminator='" + this.av_1 + "', allowSpecialFloatingPointValues=" + this.bv_1 + ', ') + ('useAlternativeNames=' + this.cv_1 + ', namingStrategy=' + toString(this.dv_1) + ', decodeEnumsCaseInsensitive=' + this.ev_1 + ', ') + ('allowTrailingComma=' + this.fv_1 + ', allowComments=' + this.gv_1 + ', classDiscriminatorMode=' + this.hv_1.toString() + ')');
};
var ClassDiscriminatorMode_NONE_instance;
var ClassDiscriminatorMode_ALL_JSON_OBJECTS_instance;
var ClassDiscriminatorMode_POLYMORPHIC_instance;
var ClassDiscriminatorMode_entriesInitialized;
function ClassDiscriminatorMode_initEntries() {
  if (ClassDiscriminatorMode_entriesInitialized)
    return Unit_instance;
  ClassDiscriminatorMode_entriesInitialized = true;
  ClassDiscriminatorMode_NONE_instance = new ClassDiscriminatorMode('NONE', 0);
  ClassDiscriminatorMode_ALL_JSON_OBJECTS_instance = new ClassDiscriminatorMode('ALL_JSON_OBJECTS', 1);
  ClassDiscriminatorMode_POLYMORPHIC_instance = new ClassDiscriminatorMode('POLYMORPHIC', 2);
}
function ClassDiscriminatorMode(name, ordinal) {
  Enum.call(this, name, ordinal);
}
function ClassDiscriminatorMode_POLYMORPHIC_getInstance() {
  ClassDiscriminatorMode_initEntries();
  return ClassDiscriminatorMode_POLYMORPHIC_instance;
}
function JsonDecoder() {
}
var jsonUnquotedLiteralDescriptor;
function Companion() {
}
var Companion_instance;
function Companion_getInstance_3() {
  return Companion_instance;
}
function JsonObject$toString$lambda(_destruct__k2r9zo) {
  // Inline function 'kotlin.collections.component1' call
  var k = _destruct__k2r9zo.r1();
  // Inline function 'kotlin.collections.component2' call
  var v = _destruct__k2r9zo.s1();
  // Inline function 'kotlin.text.buildString' call
  // Inline function 'kotlin.apply' call
  var this_0 = StringBuilder_init_$Create$();
  printQuoted(this_0, k);
  this_0.l7(_Char___init__impl__6a9atx(58));
  this_0.j7(v);
  return this_0.toString();
}
function JsonObject(content) {
  JsonElement.call(this);
  this.kv_1 = content;
}
protoOf(JsonObject).equals = function (other) {
  return equals(this.kv_1, other);
};
protoOf(JsonObject).hashCode = function () {
  return hashCode(this.kv_1);
};
protoOf(JsonObject).toString = function () {
  var tmp = this.kv_1.y1();
  return joinToString(tmp, ',', '{', '}', VOID, VOID, JsonObject$toString$lambda);
};
protoOf(JsonObject).lv = function (key) {
  return this.kv_1.t1(key);
};
protoOf(JsonObject).t1 = function (key) {
  if (!(!(key == null) ? typeof key === 'string' : false))
    return false;
  return this.lv((!(key == null) ? typeof key === 'string' : false) ? key : THROW_CCE());
};
protoOf(JsonObject).db = function (key) {
  return this.kv_1.v1(key);
};
protoOf(JsonObject).v1 = function (key) {
  if (!(!(key == null) ? typeof key === 'string' : false))
    return null;
  return this.db((!(key == null) ? typeof key === 'string' : false) ? key : THROW_CCE());
};
protoOf(JsonObject).k = function () {
  return this.kv_1.k();
};
protoOf(JsonObject).y1 = function () {
  return this.kv_1.y1();
};
protoOf(JsonObject).w1 = function () {
  return this.kv_1.w1();
};
protoOf(JsonObject).i = function () {
  return this.kv_1.i();
};
protoOf(JsonObject).x1 = function () {
  return this.kv_1.x1();
};
function Companion_0() {
}
var Companion_instance_0;
function Companion_getInstance_4() {
  return Companion_instance_0;
}
function JsonElement() {
}
function Companion_1() {
}
var Companion_instance_1;
function Companion_getInstance_5() {
  return Companion_instance_1;
}
function JsonPrimitive() {
  JsonElement.call(this);
}
protoOf(JsonPrimitive).toString = function () {
  return this.nv();
};
function Companion_2() {
}
var Companion_instance_2;
function Companion_getInstance_6() {
  return Companion_instance_2;
}
function JsonArray(content) {
  JsonElement.call(this);
  this.ov_1 = content;
}
protoOf(JsonArray).equals = function (other) {
  return equals(this.ov_1, other);
};
protoOf(JsonArray).hashCode = function () {
  return hashCode(this.ov_1);
};
protoOf(JsonArray).toString = function () {
  return joinToString(this.ov_1, ',', '[', ']');
};
protoOf(JsonArray).pv = function (element) {
  return this.ov_1.l(element);
};
protoOf(JsonArray).l = function (element) {
  if (!(element instanceof JsonElement))
    return false;
  return this.pv(element instanceof JsonElement ? element : THROW_CCE());
};
protoOf(JsonArray).j = function (index) {
  return this.ov_1.j(index);
};
protoOf(JsonArray).qv = function (element) {
  return this.ov_1.m(element);
};
protoOf(JsonArray).m = function (element) {
  if (!(element instanceof JsonElement))
    return -1;
  return this.qv(element instanceof JsonElement ? element : THROW_CCE());
};
protoOf(JsonArray).k = function () {
  return this.ov_1.k();
};
protoOf(JsonArray).f = function () {
  return this.ov_1.f();
};
protoOf(JsonArray).i = function () {
  return this.ov_1.i();
};
function get_intOrNull(_this__u8e3s4) {
  _init_properties_JsonElement_kt__7cbdc2();
  // Inline function 'kotlinx.serialization.json.mapExceptionsToNull' call
  var tmp;
  try {
    tmp = (new StringJsonLexer(_this__u8e3s4.nv())).rv();
  } catch ($p) {
    var tmp_0;
    if ($p instanceof JsonDecodingException) {
      var e = $p;
      tmp_0 = null;
    } else {
      throw $p;
    }
    tmp = tmp_0;
  }
  var tmp0_elvis_lhs = tmp;
  var tmp_1;
  if (tmp0_elvis_lhs == null) {
    return null;
  } else {
    tmp_1 = tmp0_elvis_lhs;
  }
  var result = tmp_1;
  // Inline function 'kotlin.ranges.contains' call
  var this_0 = numberRangeToNumber(-2147483648, 2147483647);
  if (!contains(isInterface(this_0, ClosedRange) ? this_0 : THROW_CCE(), result))
    return null;
  return result.x();
}
function JsonPrimitive_0(value) {
  _init_properties_JsonElement_kt__7cbdc2();
  if (value == null)
    return JsonNull_getInstance();
  return new JsonLiteral(value, false);
}
function get_doubleOrNull(_this__u8e3s4) {
  _init_properties_JsonElement_kt__7cbdc2();
  return toDoubleOrNull(_this__u8e3s4.nv());
}
function get_booleanOrNull(_this__u8e3s4) {
  _init_properties_JsonElement_kt__7cbdc2();
  return toBooleanStrictOrNull(_this__u8e3s4.nv());
}
function get_jsonObject(_this__u8e3s4) {
  _init_properties_JsonElement_kt__7cbdc2();
  var tmp0_elvis_lhs = _this__u8e3s4 instanceof JsonObject ? _this__u8e3s4 : null;
  var tmp;
  if (tmp0_elvis_lhs == null) {
    error(_this__u8e3s4, 'JsonObject');
  } else {
    tmp = tmp0_elvis_lhs;
  }
  return tmp;
}
function JsonNull() {
  JsonNull_instance = this;
  JsonPrimitive.call(this);
  this.sv_1 = 'null';
}
protoOf(JsonNull).mv = function () {
  return false;
};
protoOf(JsonNull).nv = function () {
  return this.sv_1;
};
var JsonNull_instance;
function JsonNull_getInstance() {
  if (JsonNull_instance == null)
    new JsonNull();
  return JsonNull_instance;
}
function JsonLiteral(body, isString, coerceToInlineType) {
  coerceToInlineType = coerceToInlineType === VOID ? null : coerceToInlineType;
  JsonPrimitive.call(this);
  this.tv_1 = isString;
  this.uv_1 = coerceToInlineType;
  this.vv_1 = toString_0(body);
  if (!(this.uv_1 == null)) {
    // Inline function 'kotlin.require' call
    // Inline function 'kotlin.require' call
    if (!this.uv_1.bi()) {
      var message = 'Failed requirement.';
      throw IllegalArgumentException_init_$Create$(toString_0(message));
    }
  }
}
protoOf(JsonLiteral).mv = function () {
  return this.tv_1;
};
protoOf(JsonLiteral).nv = function () {
  return this.vv_1;
};
protoOf(JsonLiteral).toString = function () {
  var tmp;
  if (this.tv_1) {
    // Inline function 'kotlin.text.buildString' call
    // Inline function 'kotlin.apply' call
    var this_0 = StringBuilder_init_$Create$();
    printQuoted(this_0, this.vv_1);
    tmp = this_0.toString();
  } else {
    tmp = this.vv_1;
  }
  return tmp;
};
protoOf(JsonLiteral).equals = function (other) {
  if (this === other)
    return true;
  if (other == null || !getKClassFromExpression(this).equals(getKClassFromExpression(other)))
    return false;
  if (!(other instanceof JsonLiteral))
    THROW_CCE();
  if (!(this.tv_1 === other.tv_1))
    return false;
  if (!(this.vv_1 === other.vv_1))
    return false;
  return true;
};
protoOf(JsonLiteral).hashCode = function () {
  var result = getBooleanHashCode(this.tv_1);
  result = imul(31, result) + getStringHashCode(this.vv_1) | 0;
  return result;
};
function error(_this__u8e3s4, element) {
  _init_properties_JsonElement_kt__7cbdc2();
  throw IllegalArgumentException_init_$Create$('Element ' + toString_0(getKClassFromExpression(_this__u8e3s4)) + ' is not a ' + element);
}
function JsonPrimitive_1(value) {
  _init_properties_JsonElement_kt__7cbdc2();
  if (value == null)
    return JsonNull_getInstance();
  return new JsonLiteral(value, true);
}
function JsonPrimitive_2(value) {
  _init_properties_JsonElement_kt__7cbdc2();
  if (value == null)
    return JsonNull_getInstance();
  return new JsonLiteral(value, false);
}
function get_int(_this__u8e3s4) {
  _init_properties_JsonElement_kt__7cbdc2();
  // Inline function 'kotlinx.serialization.json.mapExceptions' call
  var tmp;
  try {
    tmp = (new StringJsonLexer(_this__u8e3s4.nv())).rv();
  } catch ($p) {
    var tmp_0;
    if ($p instanceof JsonDecodingException) {
      var e = $p;
      throw NumberFormatException_init_$Create$(e.message);
    } else {
      throw $p;
    }
  }
  var result = tmp;
  // Inline function 'kotlin.ranges.contains' call
  var this_0 = numberRangeToNumber(-2147483648, 2147483647);
  if (!contains(isInterface(this_0, ClosedRange) ? this_0 : THROW_CCE(), result))
    throw NumberFormatException_init_$Create$(_this__u8e3s4.nv() + ' is not an Int');
  return result.x();
}
function get_long(_this__u8e3s4) {
  _init_properties_JsonElement_kt__7cbdc2();
  // Inline function 'kotlinx.serialization.json.mapExceptions' call
  var tmp;
  try {
    tmp = (new StringJsonLexer(_this__u8e3s4.nv())).rv();
  } catch ($p) {
    var tmp_0;
    if ($p instanceof JsonDecodingException) {
      var e = $p;
      throw NumberFormatException_init_$Create$(e.message);
    } else {
      throw $p;
    }
  }
  return tmp;
}
function get_float(_this__u8e3s4) {
  _init_properties_JsonElement_kt__7cbdc2();
  // Inline function 'kotlin.text.toFloat' call
  var this_0 = _this__u8e3s4.nv();
  // Inline function 'kotlin.js.unsafeCast' call
  // Inline function 'kotlin.js.asDynamic' call
  return toDouble(this_0);
}
function get_double(_this__u8e3s4) {
  _init_properties_JsonElement_kt__7cbdc2();
  return toDouble(_this__u8e3s4.nv());
}
function get_contentOrNull(_this__u8e3s4) {
  _init_properties_JsonElement_kt__7cbdc2();
  var tmp;
  if (_this__u8e3s4 instanceof JsonNull) {
    tmp = null;
  } else {
    tmp = _this__u8e3s4.nv();
  }
  return tmp;
}
function get_jsonPrimitive(_this__u8e3s4) {
  _init_properties_JsonElement_kt__7cbdc2();
  var tmp0_elvis_lhs = _this__u8e3s4 instanceof JsonPrimitive ? _this__u8e3s4 : null;
  var tmp;
  if (tmp0_elvis_lhs == null) {
    error(_this__u8e3s4, 'JsonPrimitive');
  } else {
    tmp = tmp0_elvis_lhs;
  }
  return tmp;
}
var properties_initialized_JsonElement_kt_abxy8s;
function _init_properties_JsonElement_kt__7cbdc2() {
  if (!properties_initialized_JsonElement_kt_abxy8s) {
    properties_initialized_JsonElement_kt_abxy8s = true;
    jsonUnquotedLiteralDescriptor = InlinePrimitiveDescriptor('kotlinx.serialization.json.JsonUnquotedLiteral', serializer(StringCompanionObject_instance));
  }
}
function JsonObjectBuilder() {
  var tmp = this;
  // Inline function 'kotlin.collections.linkedMapOf' call
  tmp.wv_1 = LinkedHashMap_init_$Create$();
}
protoOf(JsonObjectBuilder).xv = function (key, element) {
  return this.wv_1.z1(key, element);
};
protoOf(JsonObjectBuilder).yv = function () {
  return new JsonObject(this.wv_1);
};
function put(_this__u8e3s4, key, value) {
  return _this__u8e3s4.xv(key, JsonPrimitive_1(value));
}
function put_0(_this__u8e3s4, key, value) {
  return _this__u8e3s4.xv(key, JsonPrimitive_2(value));
}
function put_1(_this__u8e3s4, key, value) {
  return _this__u8e3s4.xv(key, JsonPrimitive_0(value));
}
function putJsonArray(_this__u8e3s4, key, builderAction) {
  // Inline function 'kotlinx.serialization.json.buildJsonArray' call
  var builder = new JsonArrayBuilder();
  builderAction(builder);
  var tmp$ret$0 = builder.yv();
  return _this__u8e3s4.xv(key, tmp$ret$0);
}
function JsonArrayBuilder() {
  var tmp = this;
  // Inline function 'kotlin.collections.mutableListOf' call
  tmp.zv_1 = ArrayList_init_$Create$();
}
protoOf(JsonArrayBuilder).aw = function (element) {
  // Inline function 'kotlin.collections.plusAssign' call
  this.zv_1.d(element);
  return true;
};
protoOf(JsonArrayBuilder).yv = function () {
  return new JsonArray(this.zv_1);
};
function add(_this__u8e3s4, value) {
  return _this__u8e3s4.aw(JsonPrimitive_1(value));
}
function JsonObjectDescriptor() {
  JsonObjectDescriptor_instance = this;
  this.bw_1 = MapSerializer(serializer(StringCompanionObject_instance), JsonElementSerializer_getInstance()).qh();
  this.cw_1 = 'kotlinx.serialization.json.JsonObject';
}
protoOf(JsonObjectDescriptor).yh = function () {
  return this.cw_1;
};
protoOf(JsonObjectDescriptor).ei = function (index) {
  return this.bw_1.ei(index);
};
protoOf(JsonObjectDescriptor).fi = function (name) {
  return this.bw_1.fi(name);
};
protoOf(JsonObjectDescriptor).gi = function (index) {
  return this.bw_1.gi(index);
};
protoOf(JsonObjectDescriptor).hi = function (index) {
  return this.bw_1.hi(index);
};
protoOf(JsonObjectDescriptor).ii = function (index) {
  return this.bw_1.ii(index);
};
protoOf(JsonObjectDescriptor).zh = function () {
  return this.bw_1.zh();
};
protoOf(JsonObjectDescriptor).ai = function () {
  return this.bw_1.ai();
};
protoOf(JsonObjectDescriptor).bi = function () {
  return this.bw_1.bi();
};
protoOf(JsonObjectDescriptor).ci = function () {
  return this.bw_1.ci();
};
protoOf(JsonObjectDescriptor).di = function () {
  return this.bw_1.di();
};
var JsonObjectDescriptor_instance;
function JsonObjectDescriptor_getInstance() {
  if (JsonObjectDescriptor_instance == null)
    new JsonObjectDescriptor();
  return JsonObjectDescriptor_instance;
}
function JsonObjectSerializer() {
  JsonObjectSerializer_instance = this;
  this.dw_1 = JsonObjectDescriptor_getInstance();
}
protoOf(JsonObjectSerializer).qh = function () {
  return this.dw_1;
};
protoOf(JsonObjectSerializer).rh = function (decoder) {
  verify(decoder);
  return new JsonObject(MapSerializer(serializer(StringCompanionObject_instance), JsonElementSerializer_getInstance()).rh(decoder));
};
var JsonObjectSerializer_instance;
function JsonObjectSerializer_getInstance() {
  if (JsonObjectSerializer_instance == null)
    new JsonObjectSerializer();
  return JsonObjectSerializer_instance;
}
function JsonElementSerializer$descriptor$lambda($this$buildSerialDescriptor) {
  $this$buildSerialDescriptor.vi('JsonPrimitive', defer(JsonElementSerializer$descriptor$lambda$lambda));
  $this$buildSerialDescriptor.vi('JsonNull', defer(JsonElementSerializer$descriptor$lambda$lambda_0));
  $this$buildSerialDescriptor.vi('JsonLiteral', defer(JsonElementSerializer$descriptor$lambda$lambda_1));
  $this$buildSerialDescriptor.vi('JsonObject', defer(JsonElementSerializer$descriptor$lambda$lambda_2));
  $this$buildSerialDescriptor.vi('JsonArray', defer(JsonElementSerializer$descriptor$lambda$lambda_3));
  return Unit_instance;
}
function JsonElementSerializer$descriptor$lambda$lambda() {
  return JsonPrimitiveSerializer_getInstance().ew_1;
}
function JsonElementSerializer$descriptor$lambda$lambda_0() {
  return JsonNullSerializer_getInstance().fw_1;
}
function JsonElementSerializer$descriptor$lambda$lambda_1() {
  return JsonLiteralSerializer_getInstance().gw_1;
}
function JsonElementSerializer$descriptor$lambda$lambda_2() {
  return JsonObjectSerializer_getInstance().dw_1;
}
function JsonElementSerializer$descriptor$lambda$lambda_3() {
  return JsonArraySerializer_getInstance().hw_1;
}
function JsonElementSerializer() {
  JsonElementSerializer_instance = this;
  var tmp = this;
  var tmp_0 = SEALED_getInstance();
  tmp.iw_1 = buildSerialDescriptor('kotlinx.serialization.json.JsonElement', tmp_0, [], JsonElementSerializer$descriptor$lambda);
}
protoOf(JsonElementSerializer).qh = function () {
  return this.iw_1;
};
protoOf(JsonElementSerializer).rh = function (decoder) {
  var input = asJsonDecoder(decoder);
  return input.jv();
};
var JsonElementSerializer_instance;
function JsonElementSerializer_getInstance() {
  if (JsonElementSerializer_instance == null)
    new JsonElementSerializer();
  return JsonElementSerializer_instance;
}
function JsonPrimitiveSerializer() {
  JsonPrimitiveSerializer_instance = this;
  this.ew_1 = buildSerialDescriptor('kotlinx.serialization.json.JsonPrimitive', STRING_getInstance(), []);
}
protoOf(JsonPrimitiveSerializer).qh = function () {
  return this.ew_1;
};
protoOf(JsonPrimitiveSerializer).rh = function (decoder) {
  var result = asJsonDecoder(decoder).jv();
  if (!(result instanceof JsonPrimitive))
    throw JsonDecodingException_0(-1, 'Unexpected JSON element, expected JsonPrimitive, had ' + toString_0(getKClassFromExpression(result)), toString_0(result));
  return result;
};
var JsonPrimitiveSerializer_instance;
function JsonPrimitiveSerializer_getInstance() {
  if (JsonPrimitiveSerializer_instance == null)
    new JsonPrimitiveSerializer();
  return JsonPrimitiveSerializer_instance;
}
function JsonArrayDescriptor() {
  JsonArrayDescriptor_instance = this;
  this.jw_1 = ListSerializer(JsonElementSerializer_getInstance()).qh();
  this.kw_1 = 'kotlinx.serialization.json.JsonArray';
}
protoOf(JsonArrayDescriptor).yh = function () {
  return this.kw_1;
};
protoOf(JsonArrayDescriptor).ei = function (index) {
  return this.jw_1.ei(index);
};
protoOf(JsonArrayDescriptor).fi = function (name) {
  return this.jw_1.fi(name);
};
protoOf(JsonArrayDescriptor).gi = function (index) {
  return this.jw_1.gi(index);
};
protoOf(JsonArrayDescriptor).hi = function (index) {
  return this.jw_1.hi(index);
};
protoOf(JsonArrayDescriptor).ii = function (index) {
  return this.jw_1.ii(index);
};
protoOf(JsonArrayDescriptor).zh = function () {
  return this.jw_1.zh();
};
protoOf(JsonArrayDescriptor).ai = function () {
  return this.jw_1.ai();
};
protoOf(JsonArrayDescriptor).bi = function () {
  return this.jw_1.bi();
};
protoOf(JsonArrayDescriptor).ci = function () {
  return this.jw_1.ci();
};
protoOf(JsonArrayDescriptor).di = function () {
  return this.jw_1.di();
};
var JsonArrayDescriptor_instance;
function JsonArrayDescriptor_getInstance() {
  if (JsonArrayDescriptor_instance == null)
    new JsonArrayDescriptor();
  return JsonArrayDescriptor_instance;
}
function JsonArraySerializer() {
  JsonArraySerializer_instance = this;
  this.hw_1 = JsonArrayDescriptor_getInstance();
}
protoOf(JsonArraySerializer).qh = function () {
  return this.hw_1;
};
protoOf(JsonArraySerializer).rh = function (decoder) {
  verify(decoder);
  return new JsonArray(ListSerializer(JsonElementSerializer_getInstance()).rh(decoder));
};
var JsonArraySerializer_instance;
function JsonArraySerializer_getInstance() {
  if (JsonArraySerializer_instance == null)
    new JsonArraySerializer();
  return JsonArraySerializer_instance;
}
function JsonNullSerializer() {
  JsonNullSerializer_instance = this;
  this.fw_1 = buildSerialDescriptor('kotlinx.serialization.json.JsonNull', ENUM_getInstance(), []);
}
protoOf(JsonNullSerializer).qh = function () {
  return this.fw_1;
};
protoOf(JsonNullSerializer).rh = function (decoder) {
  verify(decoder);
  if (decoder.kj()) {
    throw new JsonDecodingException("Expected 'null' literal");
  }
  decoder.lj();
  return JsonNull_getInstance();
};
var JsonNullSerializer_instance;
function JsonNullSerializer_getInstance() {
  if (JsonNullSerializer_instance == null)
    new JsonNullSerializer();
  return JsonNullSerializer_instance;
}
function verify(decoder) {
  asJsonDecoder(decoder);
}
function defer(deferred) {
  return new defer$1(deferred);
}
function JsonLiteralSerializer() {
  JsonLiteralSerializer_instance = this;
  this.gw_1 = PrimitiveSerialDescriptor('kotlinx.serialization.json.JsonLiteral', STRING_getInstance());
}
protoOf(JsonLiteralSerializer).qh = function () {
  return this.gw_1;
};
protoOf(JsonLiteralSerializer).rh = function (decoder) {
  var result = asJsonDecoder(decoder).jv();
  if (!(result instanceof JsonLiteral))
    throw JsonDecodingException_0(-1, 'Unexpected JSON element, expected JsonLiteral, had ' + toString_0(getKClassFromExpression(result)), toString_0(result));
  return result;
};
var JsonLiteralSerializer_instance;
function JsonLiteralSerializer_getInstance() {
  if (JsonLiteralSerializer_instance == null)
    new JsonLiteralSerializer();
  return JsonLiteralSerializer_instance;
}
function asJsonDecoder(_this__u8e3s4) {
  var tmp0_elvis_lhs = isInterface(_this__u8e3s4, JsonDecoder) ? _this__u8e3s4 : null;
  var tmp;
  if (tmp0_elvis_lhs == null) {
    throw IllegalStateException_init_$Create$('This serializer can be used only with Json format.' + ('Expected Decoder to be JsonDecoder, got ' + toString_0(getKClassFromExpression(_this__u8e3s4))));
  } else {
    tmp = tmp0_elvis_lhs;
  }
  return tmp;
}
function _get_original__l7ku1m($this) {
  var tmp0 = $this.lw_1;
  // Inline function 'kotlin.getValue' call
  original$factory();
  return tmp0.s1();
}
function defer$1($deferred) {
  this.lw_1 = lazy($deferred);
}
protoOf(defer$1).yh = function () {
  return _get_original__l7ku1m(this).yh();
};
protoOf(defer$1).zh = function () {
  return _get_original__l7ku1m(this).zh();
};
protoOf(defer$1).ci = function () {
  return _get_original__l7ku1m(this).ci();
};
protoOf(defer$1).ei = function (index) {
  return _get_original__l7ku1m(this).ei(index);
};
protoOf(defer$1).fi = function (name) {
  return _get_original__l7ku1m(this).fi(name);
};
protoOf(defer$1).gi = function (index) {
  return _get_original__l7ku1m(this).gi(index);
};
protoOf(defer$1).hi = function (index) {
  return _get_original__l7ku1m(this).hi(index);
};
protoOf(defer$1).ii = function (index) {
  return _get_original__l7ku1m(this).ii(index);
};
function original$factory() {
  return getPropertyCallableRef('original', 1, KProperty1, function (receiver) {
    return _get_original__l7ku1m(receiver);
  }, null);
}
function readIfAbsent($this, descriptor, index) {
  $this.nw_1 = (!descriptor.ii(index) && descriptor.hi(index).ai());
  return $this.nw_1;
}
function JsonElementMarker$readIfAbsent$ref($boundThis) {
  var l = function (p0, p1) {
    return readIfAbsent($boundThis, p0, p1);
  };
  l.callableName = 'readIfAbsent';
  return l;
}
function JsonElementMarker(descriptor) {
  var tmp = this;
  tmp.mw_1 = new ElementMarker(descriptor, JsonElementMarker$readIfAbsent$ref(this));
  this.nw_1 = false;
}
protoOf(JsonElementMarker).ow = function (index) {
  this.mw_1.zm(index);
};
protoOf(JsonElementMarker).pw = function () {
  return this.mw_1.an();
};
function JsonDecodingException(message) {
  JsonException.call(this, message);
  captureStack(this, JsonDecodingException);
}
function JsonDecodingException_0(offset, message, input) {
  return JsonDecodingException_1(offset, message + '\nJSON input: ' + toString_0(minify(input, offset)));
}
function JsonException(message) {
  SerializationException_init_$Init$(message, this);
  captureStack(this, JsonException);
}
function JsonDecodingException_1(offset, message) {
  return new JsonDecodingException(offset >= 0 ? 'Unexpected JSON token at offset ' + offset + ': ' + message : message);
}
function minify(_this__u8e3s4, offset) {
  offset = offset === VOID ? -1 : offset;
  if (charSequenceLength(_this__u8e3s4) < 200)
    return _this__u8e3s4;
  if (offset === -1) {
    var start = charSequenceLength(_this__u8e3s4) - 60 | 0;
    if (start <= 0)
      return _this__u8e3s4;
    // Inline function 'kotlin.text.substring' call
    var endIndex = charSequenceLength(_this__u8e3s4);
    return '.....' + toString_0(charSequenceSubSequence(_this__u8e3s4, start, endIndex));
  }
  var start_0 = offset - 30 | 0;
  var end = offset + 30 | 0;
  var prefix = start_0 <= 0 ? '' : '.....';
  var suffix = end >= charSequenceLength(_this__u8e3s4) ? '' : '.....';
  var tmp4 = coerceAtLeast(start_0, 0);
  // Inline function 'kotlin.text.substring' call
  var endIndex_0 = coerceAtMost(end, charSequenceLength(_this__u8e3s4));
  return prefix + toString_0(charSequenceSubSequence(_this__u8e3s4, tmp4, endIndex_0)) + suffix;
}
function invalidTrailingComma(_this__u8e3s4, entity) {
  entity = entity === VOID ? 'object' : entity;
  _this__u8e3s4.qw('Trailing comma before the end of JSON ' + entity, _this__u8e3s4.mu_1 - 1 | 0, "Trailing commas are non-complaint JSON and not allowed by default. Use 'allowTrailingCommas = true' in 'Json {}' builder to support them.");
}
function throwInvalidFloatingPointDecoded(_this__u8e3s4, result) {
  _this__u8e3s4.rw('Unexpected special floating-point value ' + toString_0(result) + '. By default, ' + 'non-finite floating point values are prohibited because they do not conform JSON specification', VOID, "It is possible to deserialize them using 'JsonBuilder.allowSpecialFloatingPointValues = true'");
}
function JsonEncodingException(message) {
  JsonException.call(this, message);
  captureStack(this, JsonEncodingException);
}
function InvalidKeyKindException(keyDescriptor) {
  return new JsonEncodingException("Value of type '" + keyDescriptor.yh() + "' can't be used in JSON as a key in the map. " + ("It should have either primitive or enum kind, but its kind is '" + keyDescriptor.zh().toString() + "'.\n") + "Use 'allowStructuredMapKeys = true' in 'Json {}' builder to convert such maps to [key1, value1, key2, value2,...] arrays.");
}
function InvalidFloatingPointDecoded(value, key, output) {
  return JsonDecodingException_1(-1, unexpectedFpErrorMessage(value, key, output));
}
function UnknownKeyException(key, input) {
  return JsonDecodingException_1(-1, "Encountered an unknown key '" + key + "'.\n" + "Use 'ignoreUnknownKeys = true' in 'Json {}' builder to ignore unknown keys.\n" + ('Current input: ' + toString_0(minify(input))));
}
function unexpectedFpErrorMessage(value, key, output) {
  return 'Unexpected special floating-point value ' + toString_0(value) + ' with key ' + key + '. By default, ' + 'non-finite floating point values are prohibited because they do not conform JSON specification. ' + "It is possible to deserialize them using 'JsonBuilder.allowSpecialFloatingPointValues = true'\n" + ('Current output: ' + toString_0(minify(output)));
}
function get_JsonDeserializationNamesKey() {
  _init_properties_JsonNamesMap_kt__cbbp0k();
  return JsonDeserializationNamesKey;
}
var JsonDeserializationNamesKey;
var JsonSerializationNamesKey;
function getJsonNameIndex(_this__u8e3s4, json, name) {
  _init_properties_JsonNamesMap_kt__cbbp0k();
  if (decodeCaseInsensitive(json, _this__u8e3s4)) {
    // Inline function 'kotlin.text.lowercase' call
    // Inline function 'kotlin.js.asDynamic' call
    var tmp$ret$1 = name.toLowerCase();
    return getJsonNameIndexSlowPath(_this__u8e3s4, json, tmp$ret$1);
  }
  var strategy = namingStrategy(_this__u8e3s4, json);
  if (!(strategy == null))
    return getJsonNameIndexSlowPath(_this__u8e3s4, json, name);
  var index = _this__u8e3s4.fi(name);
  if (!(index === -3))
    return index;
  if (!json.zt_1.cv_1)
    return index;
  return getJsonNameIndexSlowPath(_this__u8e3s4, json, name);
}
function namingStrategy(_this__u8e3s4, json) {
  _init_properties_JsonNamesMap_kt__cbbp0k();
  return equals(_this__u8e3s4.zh(), CLASS_getInstance()) ? json.zt_1.dv_1 : null;
}
function deserializationNamesMap(_this__u8e3s4, descriptor) {
  _init_properties_JsonNamesMap_kt__cbbp0k();
  var tmp = get_schemaCache(_this__u8e3s4);
  var tmp_0 = get_JsonDeserializationNamesKey();
  return tmp.tw(descriptor, tmp_0, deserializationNamesMap$lambda(descriptor, _this__u8e3s4));
}
function decodeCaseInsensitive(_this__u8e3s4, descriptor) {
  _init_properties_JsonNamesMap_kt__cbbp0k();
  return _this__u8e3s4.zt_1.ev_1 && equals(descriptor.zh(), ENUM_getInstance());
}
function getJsonNameIndexSlowPath(_this__u8e3s4, json, name) {
  _init_properties_JsonNamesMap_kt__cbbp0k();
  var tmp0_elvis_lhs = deserializationNamesMap(json, _this__u8e3s4).v1(name);
  return tmp0_elvis_lhs == null ? -3 : tmp0_elvis_lhs;
}
function buildDeserializationNamesMap(_this__u8e3s4, json) {
  _init_properties_JsonNamesMap_kt__cbbp0k();
  // Inline function 'kotlin.collections.mutableMapOf' call
  var builder = LinkedHashMap_init_$Create$();
  var useLowercaseEnums = decodeCaseInsensitive(json, _this__u8e3s4);
  var strategyForClasses = namingStrategy(_this__u8e3s4, json);
  var inductionVariable = 0;
  var last = _this__u8e3s4.ci();
  if (inductionVariable < last)
    do {
      var i = inductionVariable;
      inductionVariable = inductionVariable + 1 | 0;
      // Inline function 'kotlin.collections.filterIsInstance' call
      var tmp0 = _this__u8e3s4.gi(i);
      // Inline function 'kotlin.collections.filterIsInstanceTo' call
      var destination = ArrayList_init_$Create$();
      var _iterator__ex2g4s = tmp0.f();
      while (_iterator__ex2g4s.g()) {
        var element = _iterator__ex2g4s.h();
        if (element instanceof JsonNames) {
          destination.d(element);
        }
      }
      var tmp0_safe_receiver = singleOrNull(destination);
      var tmp1_safe_receiver = tmp0_safe_receiver == null ? null : tmp0_safe_receiver.uw_1;
      if (tmp1_safe_receiver == null)
        null;
      else {
        // Inline function 'kotlin.collections.forEach' call
        var inductionVariable_0 = 0;
        var last_0 = tmp1_safe_receiver.length;
        while (inductionVariable_0 < last_0) {
          var element_0 = tmp1_safe_receiver[inductionVariable_0];
          inductionVariable_0 = inductionVariable_0 + 1 | 0;
          var tmp;
          if (useLowercaseEnums) {
            // Inline function 'kotlin.text.lowercase' call
            // Inline function 'kotlin.js.asDynamic' call
            tmp = element_0.toLowerCase();
          } else {
            tmp = element_0;
          }
          buildDeserializationNamesMap$putOrThrow(builder, _this__u8e3s4, tmp, i);
        }
      }
      var tmp_0;
      if (useLowercaseEnums) {
        // Inline function 'kotlin.text.lowercase' call
        // Inline function 'kotlin.js.asDynamic' call
        tmp_0 = _this__u8e3s4.ei(i).toLowerCase();
      } else if (!(strategyForClasses == null)) {
        tmp_0 = strategyForClasses.vw(_this__u8e3s4, i, _this__u8e3s4.ei(i));
      } else {
        tmp_0 = null;
      }
      var nameToPut = tmp_0;
      if (nameToPut == null)
        null;
      else {
        // Inline function 'kotlin.let' call
        buildDeserializationNamesMap$putOrThrow(builder, _this__u8e3s4, nameToPut, i);
      }
    }
     while (inductionVariable < last);
  // Inline function 'kotlin.collections.ifEmpty' call
  var tmp_1;
  if (builder.k()) {
    tmp_1 = emptyMap();
  } else {
    tmp_1 = builder;
  }
  return tmp_1;
}
function buildDeserializationNamesMap$putOrThrow(_this__u8e3s4, $this_buildDeserializationNamesMap, name, index) {
  var entity = equals($this_buildDeserializationNamesMap.zh(), ENUM_getInstance()) ? 'enum value' : 'property';
  // Inline function 'kotlin.collections.contains' call
  // Inline function 'kotlin.collections.containsKey' call
  if ((isInterface(_this__u8e3s4, KtMap) ? _this__u8e3s4 : THROW_CCE()).t1(name)) {
    throw new JsonException("The suggested name '" + name + "' for " + entity + ' ' + $this_buildDeserializationNamesMap.ei(index) + ' is already one of the names for ' + entity + ' ' + ($this_buildDeserializationNamesMap.ei(getValue(_this__u8e3s4, name)) + ' in ' + toString_0($this_buildDeserializationNamesMap)));
  }
  // Inline function 'kotlin.collections.set' call
  _this__u8e3s4.z1(name, index);
}
function deserializationNamesMap$lambda($descriptor, $this_deserializationNamesMap) {
  return function () {
    return buildDeserializationNamesMap($descriptor, $this_deserializationNamesMap);
  };
}
var properties_initialized_JsonNamesMap_kt_ljpf42;
function _init_properties_JsonNamesMap_kt__cbbp0k() {
  if (!properties_initialized_JsonNamesMap_kt_ljpf42) {
    properties_initialized_JsonNamesMap_kt_ljpf42 = true;
    JsonDeserializationNamesKey = new Key();
    JsonSerializationNamesKey = new Key();
  }
}
function Tombstone() {
}
var Tombstone_instance;
function Tombstone_getInstance() {
  return Tombstone_instance;
}
function resize($this) {
  var newSize = imul($this.yw_1, 2);
  $this.ww_1 = copyOf($this.ww_1, newSize);
  $this.xw_1 = copyOf_0($this.xw_1, newSize);
}
function JsonPath() {
  var tmp = this;
  // Inline function 'kotlin.arrayOfNulls' call
  tmp.ww_1 = Array(8);
  var tmp_0 = this;
  var tmp_1 = 0;
  var tmp_2 = new Int32Array(8);
  while (tmp_1 < 8) {
    tmp_2[tmp_1] = -1;
    tmp_1 = tmp_1 + 1 | 0;
  }
  tmp_0.xw_1 = tmp_2;
  this.yw_1 = -1;
}
protoOf(JsonPath).zw = function (sd) {
  this.yw_1 = this.yw_1 + 1 | 0;
  var depth = this.yw_1;
  if (depth === this.ww_1.length) {
    resize(this);
  }
  this.ww_1[depth] = sd;
};
protoOf(JsonPath).ax = function (index) {
  this.xw_1[this.yw_1] = index;
};
protoOf(JsonPath).bx = function (key) {
  var tmp;
  if (!(this.xw_1[this.yw_1] === -2)) {
    this.yw_1 = this.yw_1 + 1 | 0;
    tmp = this.yw_1 === this.ww_1.length;
  } else {
    tmp = false;
  }
  if (tmp) {
    resize(this);
  }
  this.ww_1[this.yw_1] = key;
  this.xw_1[this.yw_1] = -2;
};
protoOf(JsonPath).cx = function () {
  if (this.xw_1[this.yw_1] === -2) {
    this.ww_1[this.yw_1] = Tombstone_instance;
  }
};
protoOf(JsonPath).dx = function () {
  var depth = this.yw_1;
  if (this.xw_1[depth] === -2) {
    this.xw_1[depth] = -1;
    this.yw_1 = this.yw_1 - 1 | 0;
  }
  if (!(this.yw_1 === -1)) {
    this.yw_1 = this.yw_1 - 1 | 0;
  }
};
protoOf(JsonPath).ex = function () {
  // Inline function 'kotlin.text.buildString' call
  // Inline function 'kotlin.apply' call
  var this_0 = StringBuilder_init_$Create$();
  this_0.k7('$');
  // Inline function 'kotlin.repeat' call
  var times = this.yw_1 + 1 | 0;
  var inductionVariable = 0;
  if (inductionVariable < times)
    do {
      var index = inductionVariable;
      inductionVariable = inductionVariable + 1 | 0;
      var element = this.ww_1[index];
      if (!(element == null) ? isInterface(element, SerialDescriptor) : false) {
        if (equals(element.zh(), LIST_getInstance())) {
          if (!(this.xw_1[index] === -1)) {
            this_0.k7('[');
            this_0.ca(this.xw_1[index]);
            this_0.k7(']');
          }
        } else {
          var idx = this.xw_1[index];
          if (idx >= 0) {
            this_0.k7('.');
            this_0.k7(element.ei(idx));
          }
        }
      } else {
        if (!(element === Tombstone_instance)) {
          this_0.k7('[');
          this_0.k7("'");
          this_0.j7(element);
          this_0.k7("'");
          this_0.k7(']');
        }
      }
    }
     while (inductionVariable < times);
  return this_0.toString();
};
protoOf(JsonPath).toString = function () {
  return this.ex();
};
function readObject($this) {
  // Inline function 'kotlinx.serialization.json.internal.JsonTreeReader.readObjectImpl' call
  var lastToken = $this.fx_1.jx(6);
  if ($this.fx_1.kx() === 4) {
    $this.fx_1.rw('Unexpected leading comma');
  }
  // Inline function 'kotlin.collections.linkedMapOf' call
  var result = LinkedHashMap_init_$Create$();
  $l$loop: while ($this.fx_1.lx()) {
    var key = $this.gx_1 ? $this.fx_1.nx() : $this.fx_1.mx();
    $this.fx_1.jx(5);
    var element = $this.ox();
    // Inline function 'kotlin.collections.set' call
    result.z1(key, element);
    lastToken = $this.fx_1.px();
    var tmp0_subject = lastToken;
    if (tmp0_subject !== 4)
      if (tmp0_subject === 7)
        break $l$loop;
      else {
        $this.fx_1.rw('Expected end of the object or comma');
      }
  }
  if (lastToken === 6) {
    $this.fx_1.jx(7);
  } else if (lastToken === 4) {
    if (!$this.hx_1) {
      invalidTrailingComma($this.fx_1);
    }
    $this.fx_1.jx(7);
  }
  return new JsonObject(result);
}
function readObject_0($this, _this__u8e3s4, $completion) {
  var tmp = new $readObjectCOROUTINE$0($this, _this__u8e3s4, $completion);
  tmp.y7_1 = Unit_instance;
  tmp.z7_1 = null;
  return tmp.e8();
}
function readArray($this) {
  var lastToken = $this.fx_1.px();
  if ($this.fx_1.kx() === 4) {
    $this.fx_1.rw('Unexpected leading comma');
  }
  // Inline function 'kotlin.collections.arrayListOf' call
  var result = ArrayList_init_$Create$();
  while ($this.fx_1.lx()) {
    var element = $this.ox();
    result.d(element);
    lastToken = $this.fx_1.px();
    if (!(lastToken === 4)) {
      var tmp0 = $this.fx_1;
      // Inline function 'kotlinx.serialization.json.internal.AbstractJsonLexer.require' call
      var condition = lastToken === 9;
      var position = tmp0.mu_1;
      if (!condition) {
        var tmp$ret$1 = 'Expected end of the array or comma';
        tmp0.rw(tmp$ret$1, position);
      }
    }
  }
  if (lastToken === 8) {
    $this.fx_1.jx(9);
  } else if (lastToken === 4) {
    if (!$this.hx_1) {
      invalidTrailingComma($this.fx_1, 'array');
    }
    $this.fx_1.jx(9);
  }
  return new JsonArray(result);
}
function readValue($this, isString) {
  var tmp;
  if ($this.gx_1 || !isString) {
    tmp = $this.fx_1.nx();
  } else {
    tmp = $this.fx_1.mx();
  }
  var string = tmp;
  if (!isString && string === 'null')
    return JsonNull_getInstance();
  return new JsonLiteral(string, isString);
}
function readDeepRecursive($this) {
  return invoke(new DeepRecursiveFunction(JsonTreeReader$readDeepRecursive$slambda_0($this, null)), Unit_instance);
}
function JsonTreeReader$readDeepRecursive$slambda(this$0, resultContinuation) {
  this.ny_1 = this$0;
  CoroutineImpl.call(this, resultContinuation);
}
protoOf(JsonTreeReader$readDeepRecursive$slambda).sy = function ($this$DeepRecursiveFunction, it, $completion) {
  var tmp = this.ty($this$DeepRecursiveFunction, it, $completion);
  tmp.y7_1 = Unit_instance;
  tmp.z7_1 = null;
  return tmp.e8();
};
protoOf(JsonTreeReader$readDeepRecursive$slambda).k8 = function (p1, p2, $completion) {
  var tmp = p1 instanceof DeepRecursiveScope ? p1 : THROW_CCE();
  return this.sy(tmp, p2 instanceof Unit ? p2 : THROW_CCE(), $completion);
};
protoOf(JsonTreeReader$readDeepRecursive$slambda).e8 = function () {
  var suspendResult = this.y7_1;
  $sm: do
    try {
      var tmp = this.w7_1;
      switch (tmp) {
        case 0:
          this.x7_1 = 3;
          this.qy_1 = this.ny_1.fx_1.kx();
          if (this.qy_1 === 1) {
            this.ry_1 = readValue(this.ny_1, true);
            this.w7_1 = 2;
            continue $sm;
          } else {
            if (this.qy_1 === 0) {
              this.ry_1 = readValue(this.ny_1, false);
              this.w7_1 = 2;
              continue $sm;
            } else {
              if (this.qy_1 === 6) {
                this.w7_1 = 1;
                suspendResult = readObject_0(this.ny_1, this.oy_1, this);
                if (suspendResult === get_COROUTINE_SUSPENDED()) {
                  return suspendResult;
                }
                continue $sm;
              } else {
                if (this.qy_1 === 8) {
                  this.ry_1 = readArray(this.ny_1);
                  this.w7_1 = 2;
                  continue $sm;
                } else {
                  var tmp_0 = this;
                  this.ny_1.fx_1.rw("Can't begin reading element, unexpected token");
                }
              }
            }
          }

          break;
        case 1:
          this.ry_1 = suspendResult;
          this.w7_1 = 2;
          continue $sm;
        case 2:
          return this.ry_1;
        case 3:
          throw this.z7_1;
      }
    } catch ($p) {
      var e = $p;
      if (this.x7_1 === 3) {
        throw e;
      } else {
        this.w7_1 = this.x7_1;
        this.z7_1 = e;
      }
    }
   while (true);
};
protoOf(JsonTreeReader$readDeepRecursive$slambda).ty = function ($this$DeepRecursiveFunction, it, completion) {
  var i = new JsonTreeReader$readDeepRecursive$slambda(this.ny_1, completion);
  i.oy_1 = $this$DeepRecursiveFunction;
  i.py_1 = it;
  return i;
};
function JsonTreeReader$readDeepRecursive$slambda_0(this$0, resultContinuation) {
  var i = new JsonTreeReader$readDeepRecursive$slambda(this$0, resultContinuation);
  var l = function ($this$DeepRecursiveFunction, it, $completion) {
    return i.sy($this$DeepRecursiveFunction, it, $completion);
  };
  l.$arity = 2;
  return l;
}
function $readObjectCOROUTINE$0(_this__u8e3s4, _this__u8e3s4_0, resultContinuation) {
  CoroutineImpl.call(this, resultContinuation);
  this.yx_1 = _this__u8e3s4;
  this.zx_1 = _this__u8e3s4_0;
}
protoOf($readObjectCOROUTINE$0).e8 = function () {
  var suspendResult = this.y7_1;
  $sm: do
    try {
      var tmp = this.w7_1;
      switch (tmp) {
        case 0:
          this.x7_1 = 5;
          var tmp_0 = this;
          tmp_0.ay_1 = this.yx_1;
          this.by_1 = this.ay_1;
          this.cy_1 = this.by_1.fx_1.jx(6);
          if (this.by_1.fx_1.kx() === 4) {
            this.by_1.fx_1.rw('Unexpected leading comma');
          }

          var tmp_1 = this;
          tmp_1.dy_1 = LinkedHashMap_init_$Create$();
          this.w7_1 = 1;
          continue $sm;
        case 1:
          if (!this.by_1.fx_1.lx()) {
            this.w7_1 = 4;
            continue $sm;
          }

          this.ey_1 = this.by_1.gx_1 ? this.by_1.fx_1.nx() : this.by_1.fx_1.mx();
          this.by_1.fx_1.jx(5);
          this.w7_1 = 2;
          suspendResult = this.zx_1.gf(Unit_instance, this);
          if (suspendResult === get_COROUTINE_SUSPENDED()) {
            return suspendResult;
          }

          continue $sm;
        case 2:
          var element = suspendResult;
          var tmp0 = this.dy_1;
          var key = this.ey_1;
          tmp0.z1(key, element);
          this.cy_1 = this.by_1.fx_1.px();
          var tmp0_subject = this.cy_1;
          if (tmp0_subject === 4) {
            this.w7_1 = 3;
            continue $sm;
          } else {
            if (tmp0_subject === 7) {
              this.w7_1 = 4;
              continue $sm;
            } else {
              this.by_1.fx_1.rw('Expected end of the object or comma');
            }
          }

          break;
        case 3:
          this.w7_1 = 1;
          continue $sm;
        case 4:
          if (this.cy_1 === 6) {
            this.by_1.fx_1.jx(7);
          } else if (this.cy_1 === 4) {
            if (!this.by_1.hx_1) {
              invalidTrailingComma(this.by_1.fx_1);
            }
            this.by_1.fx_1.jx(7);
          }

          return new JsonObject(this.dy_1);
        case 5:
          throw this.z7_1;
      }
    } catch ($p) {
      var e = $p;
      if (this.x7_1 === 5) {
        throw e;
      } else {
        this.w7_1 = this.x7_1;
        this.z7_1 = e;
      }
    }
   while (true);
};
function JsonTreeReader(configuration, lexer) {
  this.fx_1 = lexer;
  this.gx_1 = configuration.tu_1;
  this.hx_1 = configuration.fv_1;
  this.ix_1 = 0;
}
protoOf(JsonTreeReader).ox = function () {
  var token = this.fx_1.kx();
  var tmp;
  if (token === 1) {
    tmp = readValue(this, true);
  } else if (token === 0) {
    tmp = readValue(this, false);
  } else if (token === 6) {
    var tmp_0;
    this.ix_1 = this.ix_1 + 1 | 0;
    if (this.ix_1 === 200) {
      tmp_0 = readDeepRecursive(this);
    } else {
      tmp_0 = readObject(this);
    }
    var result = tmp_0;
    this.ix_1 = this.ix_1 - 1 | 0;
    tmp = result;
  } else if (token === 8) {
    tmp = readArray(this);
  } else {
    this.fx_1.rw('Cannot read Json element because of unexpected ' + tokenDescription(token));
  }
  return tmp;
};
function classDiscriminator(_this__u8e3s4, json) {
  var _iterator__ex2g4s = _this__u8e3s4.di().f();
  while (_iterator__ex2g4s.g()) {
    var annotation = _iterator__ex2g4s.h();
    if (annotation instanceof JsonClassDiscriminator)
      return annotation.uy_1;
  }
  return json.zt_1.av_1;
}
function Key() {
}
function DescriptorSchemaCache() {
  this.sw_1 = createMapForCache(16);
}
protoOf(DescriptorSchemaCache).vy = function (descriptor, key, value) {
  // Inline function 'kotlin.collections.getOrPut' call
  var this_0 = this.sw_1;
  var value_0 = this_0.v1(descriptor);
  var tmp;
  if (value_0 == null) {
    var answer = createMapForCache(2);
    this_0.z1(descriptor, answer);
    tmp = answer;
  } else {
    tmp = value_0;
  }
  var tmp2 = tmp;
  var tmp3 = key instanceof Key ? key : THROW_CCE();
  // Inline function 'kotlin.collections.set' call
  var value_1 = !(value == null) ? value : THROW_CCE();
  tmp2.z1(tmp3, value_1);
};
protoOf(DescriptorSchemaCache).tw = function (descriptor, key, defaultValue) {
  var tmp0_safe_receiver = this.wy(descriptor, key);
  if (tmp0_safe_receiver == null)
    null;
  else {
    // Inline function 'kotlin.let' call
    return tmp0_safe_receiver;
  }
  var value = defaultValue();
  this.vy(descriptor, key, value);
  return value;
};
protoOf(DescriptorSchemaCache).wy = function (descriptor, key) {
  var tmp0_safe_receiver = this.sw_1.v1(descriptor);
  var tmp;
  if (tmp0_safe_receiver == null) {
    tmp = null;
  } else {
    tmp = tmp0_safe_receiver.v1(key instanceof Key ? key : THROW_CCE());
  }
  var tmp_0 = tmp;
  return !(tmp_0 == null) ? tmp_0 : null;
};
function DiscriminatorHolder(discriminatorToSkip) {
  this.xy_1 = discriminatorToSkip;
}
function trySkip($this, _this__u8e3s4, unknownKey) {
  if (_this__u8e3s4 == null)
    return false;
  if (_this__u8e3s4.xy_1 === unknownKey) {
    _this__u8e3s4.xy_1 = null;
    return true;
  }
  return false;
}
function skipLeftoverElements($this, descriptor) {
  while (!($this.nk(descriptor) === -1)) {
  }
}
function checkLeadingComma($this) {
  if ($this.gu_1.kx() === 4) {
    $this.gu_1.rw('Unexpected leading comma');
  }
}
function decodeMapIndex($this) {
  var hasComma = false;
  var decodingKey = !(($this.iu_1 % 2 | 0) === 0);
  if (decodingKey) {
    if (!($this.iu_1 === -1)) {
      hasComma = $this.gu_1.zy();
    }
  } else {
    $this.gu_1.yy(_Char___init__impl__6a9atx(58));
  }
  var tmp;
  if ($this.gu_1.lx()) {
    if (decodingKey) {
      if ($this.iu_1 === -1) {
        var tmp0 = $this.gu_1;
        // Inline function 'kotlinx.serialization.json.internal.AbstractJsonLexer.require' call
        var condition = !hasComma;
        var position = tmp0.mu_1;
        if (!condition) {
          var tmp$ret$0 = 'Unexpected leading comma';
          tmp0.rw(tmp$ret$0, position);
        }
      } else {
        var tmp3 = $this.gu_1;
        // Inline function 'kotlinx.serialization.json.internal.AbstractJsonLexer.require' call
        var condition_0 = hasComma;
        var position_0 = tmp3.mu_1;
        if (!condition_0) {
          var tmp$ret$2 = 'Expected comma after the key-value pair';
          tmp3.rw(tmp$ret$2, position_0);
        }
      }
    }
    $this.iu_1 = $this.iu_1 + 1 | 0;
    tmp = $this.iu_1;
  } else {
    if (hasComma && !$this.eu_1.zt_1.fv_1) {
      invalidTrailingComma($this.gu_1);
    }
    tmp = -1;
  }
  return tmp;
}
function coerceInputValue($this, descriptor, index) {
  var tmp0 = $this.eu_1;
  var tmp$ret$1;
  $l$block_2: {
    // Inline function 'kotlinx.serialization.json.internal.tryCoerceValue' call
    var isOptional = descriptor.ii(index);
    var elementDescriptor = descriptor.hi(index);
    var tmp;
    if (isOptional && !elementDescriptor.ai()) {
      tmp = $this.gu_1.az(true);
    } else {
      tmp = false;
    }
    if (tmp) {
      tmp$ret$1 = true;
      break $l$block_2;
    }
    if (equals(elementDescriptor.zh(), ENUM_getInstance())) {
      var tmp_0;
      if (elementDescriptor.ai()) {
        tmp_0 = $this.gu_1.az(false);
      } else {
        tmp_0 = false;
      }
      if (tmp_0) {
        tmp$ret$1 = false;
        break $l$block_2;
      }
      var tmp0_elvis_lhs = $this.gu_1.bz($this.ku_1.tu_1);
      var tmp_1;
      if (tmp0_elvis_lhs == null) {
        tmp$ret$1 = false;
        break $l$block_2;
      } else {
        tmp_1 = tmp0_elvis_lhs;
      }
      var enumValue = tmp_1;
      var enumIndex = getJsonNameIndex(elementDescriptor, tmp0, enumValue);
      var coerceToNull = !tmp0.zt_1.wu_1 && elementDescriptor.ai();
      if (enumIndex === -3 && (isOptional || coerceToNull)) {
        $this.gu_1.mx();
        tmp$ret$1 = true;
        break $l$block_2;
      }
    }
    tmp$ret$1 = false;
  }
  return tmp$ret$1;
}
function decodeObjectIndex($this, descriptor) {
  var hasComma = $this.gu_1.zy();
  while ($this.gu_1.lx()) {
    hasComma = false;
    var key = decodeStringKey($this);
    $this.gu_1.yy(_Char___init__impl__6a9atx(58));
    var index = getJsonNameIndex(descriptor, $this.eu_1, key);
    var tmp;
    if (!(index === -3)) {
      var tmp_0;
      if ($this.ku_1.yu_1 && coerceInputValue($this, descriptor, index)) {
        hasComma = $this.gu_1.zy();
        tmp_0 = false;
      } else {
        var tmp0_safe_receiver = $this.lu_1;
        if (tmp0_safe_receiver == null)
          null;
        else {
          tmp0_safe_receiver.ow(index);
        }
        return index;
      }
      tmp = tmp_0;
    } else {
      tmp = true;
    }
    var isUnknown = tmp;
    if (isUnknown) {
      hasComma = handleUnknown($this, key);
    }
  }
  if (hasComma && !$this.eu_1.zt_1.fv_1) {
    invalidTrailingComma($this.gu_1);
  }
  var tmp1_safe_receiver = $this.lu_1;
  var tmp2_elvis_lhs = tmp1_safe_receiver == null ? null : tmp1_safe_receiver.pw();
  return tmp2_elvis_lhs == null ? -1 : tmp2_elvis_lhs;
}
function handleUnknown($this, key) {
  if ($this.ku_1.su_1 || trySkip($this, $this.ju_1, key)) {
    $this.gu_1.dz($this.ku_1.tu_1);
  } else {
    $this.gu_1.cz(key);
  }
  return $this.gu_1.zy();
}
function decodeListIndex($this) {
  var hasComma = $this.gu_1.zy();
  var tmp;
  if ($this.gu_1.lx()) {
    if (!($this.iu_1 === -1) && !hasComma) {
      $this.gu_1.rw('Expected end of the array or comma');
    }
    $this.iu_1 = $this.iu_1 + 1 | 0;
    tmp = $this.iu_1;
  } else {
    if (hasComma && !$this.eu_1.zt_1.fv_1) {
      invalidTrailingComma($this.gu_1, 'array');
    }
    tmp = -1;
  }
  return tmp;
}
function decodeStringKey($this) {
  var tmp;
  if ($this.ku_1.tu_1) {
    tmp = $this.gu_1.fz();
  } else {
    tmp = $this.gu_1.ez();
  }
  return tmp;
}
function StreamingJsonDecoder(json, mode, lexer, descriptor, discriminatorHolder) {
  AbstractDecoder.call(this);
  this.eu_1 = json;
  this.fu_1 = mode;
  this.gu_1 = lexer;
  this.hu_1 = this.eu_1.lk();
  this.iu_1 = -1;
  this.ju_1 = discriminatorHolder;
  this.ku_1 = this.eu_1.zt_1;
  this.lu_1 = this.ku_1.wu_1 ? null : new JsonElementMarker(descriptor);
}
protoOf(StreamingJsonDecoder).iv = function () {
  return this.eu_1;
};
protoOf(StreamingJsonDecoder).lk = function () {
  return this.hu_1;
};
protoOf(StreamingJsonDecoder).jv = function () {
  return (new JsonTreeReader(this.eu_1.zt_1, this.gu_1)).ox();
};
protoOf(StreamingJsonDecoder).xj = function (deserializer) {
  try {
    var tmp;
    if (!(deserializer instanceof AbstractPolymorphicSerializer)) {
      tmp = true;
    } else {
      tmp = this.eu_1.zt_1.zu_1;
    }
    if (tmp) {
      return deserializer.rh(this);
    }
    var discriminator = classDiscriminator(deserializer.qh(), this.eu_1);
    var tmp0_elvis_lhs = this.gu_1.gz(discriminator, this.ku_1.tu_1);
    var tmp_0;
    if (tmp0_elvis_lhs == null) {
      var tmp1 = isInterface(deserializer, DeserializationStrategy) ? deserializer : THROW_CCE();
      var tmp$ret$0;
      $l$block: {
        // Inline function 'kotlinx.serialization.json.internal.decodeSerializableValuePolymorphic' call
        var tmp_1;
        if (!(tmp1 instanceof AbstractPolymorphicSerializer)) {
          tmp_1 = true;
        } else {
          tmp_1 = this.iv().zt_1.zu_1;
        }
        if (tmp_1) {
          tmp$ret$0 = tmp1.rh(this);
          break $l$block;
        }
        var discriminator_0 = classDiscriminator(tmp1.qh(), this.iv());
        var tmp0 = this.jv();
        // Inline function 'kotlinx.serialization.json.internal.cast' call
        var serialName = tmp1.qh().yh();
        if (!(tmp0 instanceof JsonObject)) {
          var tmp_2 = getKClass(JsonObject).v8();
          var tmp_3 = getKClassFromExpression(tmp0).v8();
          var tmp$ret$1 = this.gu_1.nu_1.ex();
          throw JsonDecodingException_0(-1, 'Expected ' + tmp_2 + ', but had ' + tmp_3 + ' as the serialized body of ' + serialName + ' at element: ' + tmp$ret$1, toString_0(tmp0));
        }
        var jsonTree = tmp0;
        var tmp0_safe_receiver = jsonTree.db(discriminator_0);
        var tmp1_safe_receiver = tmp0_safe_receiver == null ? null : get_jsonPrimitive(tmp0_safe_receiver);
        var type = tmp1_safe_receiver == null ? null : get_contentOrNull(tmp1_safe_receiver);
        var tmp_4;
        try {
          tmp_4 = findPolymorphicSerializer(tmp1, this, type);
        } catch ($p) {
          var tmp_5;
          if ($p instanceof SerializationException) {
            var it = $p;
            throw JsonDecodingException_0(-1, ensureNotNull(it.message), jsonTree.toString());
          } else {
            throw $p;
          }
        }
        var tmp_6 = tmp_4;
        var actualSerializer = isInterface(tmp_6, DeserializationStrategy) ? tmp_6 : THROW_CCE();
        tmp$ret$0 = readPolymorphicJson(this.iv(), discriminator_0, jsonTree, actualSerializer);
      }
      return tmp$ret$0;
    } else {
      tmp_0 = tmp0_elvis_lhs;
    }
    var type_0 = tmp_0;
    var tmp_7;
    try {
      tmp_7 = findPolymorphicSerializer(deserializer, this, type_0);
    } catch ($p) {
      var tmp_8;
      if ($p instanceof SerializationException) {
        var it_0 = $p;
        var message = removeSuffix(substringBefore(ensureNotNull(it_0.message), _Char___init__impl__6a9atx(10)), '.');
        var hint = substringAfter(ensureNotNull(it_0.message), _Char___init__impl__6a9atx(10), '');
        this.gu_1.rw(message, VOID, hint);
      } else {
        throw $p;
      }
      tmp_7 = tmp_8;
    }
    var tmp_9 = tmp_7;
    var actualSerializer_0 = isInterface(tmp_9, DeserializationStrategy) ? tmp_9 : THROW_CCE();
    this.ju_1 = new DiscriminatorHolder(discriminator);
    return actualSerializer_0.rh(this);
  } catch ($p) {
    if ($p instanceof MissingFieldException) {
      var e = $p;
      if (contains_0(ensureNotNull(e.message), 'at path'))
        throw e;
      throw new MissingFieldException(e.uh_1, plus(e.message, ' at path: ') + this.gu_1.nu_1.ex(), e);
    } else {
      throw $p;
    }
  }
};
protoOf(StreamingJsonDecoder).yj = function (descriptor) {
  var newMode = switchMode(this.eu_1, descriptor);
  this.gu_1.nu_1.zw(descriptor);
  this.gu_1.yy(newMode.jz_1);
  checkLeadingComma(this);
  var tmp;
  switch (newMode.c2_1) {
    case 1:
    case 2:
    case 3:
      tmp = new StreamingJsonDecoder(this.eu_1, newMode, this.gu_1, descriptor, this.ju_1);
      break;
    default:
      var tmp_0;
      if (this.fu_1.equals(newMode) && this.eu_1.zt_1.wu_1) {
        tmp_0 = this;
      } else {
        tmp_0 = new StreamingJsonDecoder(this.eu_1, newMode, this.gu_1, descriptor, this.ju_1);
      }

      tmp = tmp_0;
      break;
  }
  return tmp;
};
protoOf(StreamingJsonDecoder).zj = function (descriptor) {
  if (this.eu_1.zt_1.su_1 && descriptor.ci() === 0) {
    skipLeftoverElements(this, descriptor);
  }
  if (this.gu_1.zy() && !this.eu_1.zt_1.fv_1) {
    invalidTrailingComma(this.gu_1, '');
  }
  this.gu_1.yy(this.fu_1.kz_1);
  this.gu_1.nu_1.dx();
};
protoOf(StreamingJsonDecoder).kj = function () {
  var tmp;
  var tmp0_safe_receiver = this.lu_1;
  var tmp1_elvis_lhs = tmp0_safe_receiver == null ? null : tmp0_safe_receiver.nw_1;
  if (!(tmp1_elvis_lhs == null ? false : tmp1_elvis_lhs)) {
    tmp = !this.gu_1.lz();
  } else {
    tmp = false;
  }
  return tmp;
};
protoOf(StreamingJsonDecoder).lj = function () {
  return null;
};
protoOf(StreamingJsonDecoder).jk = function (descriptor, index, deserializer, previousValue) {
  var isMapKey = this.fu_1.equals(WriteMode_MAP_getInstance()) && (index & 1) === 0;
  if (isMapKey) {
    this.gu_1.nu_1.cx();
  }
  var value = protoOf(AbstractDecoder).jk.call(this, descriptor, index, deserializer, previousValue);
  if (isMapKey) {
    this.gu_1.nu_1.bx(value);
  }
  return value;
};
protoOf(StreamingJsonDecoder).nk = function (descriptor) {
  var index;
  switch (this.fu_1.c2_1) {
    case 0:
      index = decodeObjectIndex(this, descriptor);
      break;
    case 2:
      index = decodeMapIndex(this);
      break;
    default:
      index = decodeListIndex(this);
      break;
  }
  if (!this.fu_1.equals(WriteMode_MAP_getInstance())) {
    this.gu_1.nu_1.ax(index);
  }
  return index;
};
protoOf(StreamingJsonDecoder).mj = function () {
  return this.gu_1.mz();
};
protoOf(StreamingJsonDecoder).nj = function () {
  var value = this.gu_1.rv();
  if (!value.equals(toLong(value.v2()))) {
    this.gu_1.rw("Failed to parse byte for input '" + value.toString() + "'");
  }
  return value.v2();
};
protoOf(StreamingJsonDecoder).oj = function () {
  var value = this.gu_1.rv();
  if (!value.equals(toLong(value.w2()))) {
    this.gu_1.rw("Failed to parse short for input '" + value.toString() + "'");
  }
  return value.w2();
};
protoOf(StreamingJsonDecoder).pj = function () {
  var value = this.gu_1.rv();
  if (!value.equals(toLong(value.x()))) {
    this.gu_1.rw("Failed to parse int for input '" + value.toString() + "'");
  }
  return value.x();
};
protoOf(StreamingJsonDecoder).qj = function () {
  return this.gu_1.rv();
};
protoOf(StreamingJsonDecoder).rj = function () {
  var tmp0 = this.gu_1;
  var tmp$ret$4;
  $l$block: {
    // Inline function 'kotlinx.serialization.json.internal.parseString' call
    var input = tmp0.nx();
    try {
      // Inline function 'kotlin.text.toFloat' call
      // Inline function 'kotlin.js.unsafeCast' call
      // Inline function 'kotlin.js.asDynamic' call
      tmp$ret$4 = toDouble(input);
      break $l$block;
    } catch ($p) {
      if ($p instanceof IllegalArgumentException) {
        var e = $p;
        tmp0.rw("Failed to parse type '" + 'float' + "' for input '" + input + "'");
      } else {
        throw $p;
      }
    }
  }
  var result = tmp$ret$4;
  var specialFp = this.eu_1.zt_1.bv_1;
  if (specialFp || isFinite(result))
    return result;
  throwInvalidFloatingPointDecoded(this.gu_1, result);
};
protoOf(StreamingJsonDecoder).sj = function () {
  var tmp0 = this.gu_1;
  var tmp$ret$1;
  $l$block: {
    // Inline function 'kotlinx.serialization.json.internal.parseString' call
    var input = tmp0.nx();
    try {
      tmp$ret$1 = toDouble(input);
      break $l$block;
    } catch ($p) {
      if ($p instanceof IllegalArgumentException) {
        var e = $p;
        tmp0.rw("Failed to parse type '" + 'double' + "' for input '" + input + "'");
      } else {
        throw $p;
      }
    }
  }
  var result = tmp$ret$1;
  var specialFp = this.eu_1.zt_1.bv_1;
  if (specialFp || isFinite_0(result))
    return result;
  throwInvalidFloatingPointDecoded(this.gu_1, result);
};
protoOf(StreamingJsonDecoder).tj = function () {
  var string = this.gu_1.nx();
  if (!(string.length === 1)) {
    this.gu_1.rw("Expected single char, but got '" + string + "'");
  }
  return charSequenceGet(string, 0);
};
protoOf(StreamingJsonDecoder).uj = function () {
  var tmp;
  if (this.ku_1.tu_1) {
    tmp = this.gu_1.fz();
  } else {
    tmp = this.gu_1.mx();
  }
  return tmp;
};
protoOf(StreamingJsonDecoder).vj = function (descriptor) {
  return get_isUnsignedNumber(descriptor) ? new JsonDecoderForUnsignedTypes(this.gu_1, this.eu_1) : protoOf(AbstractDecoder).vj.call(this, descriptor);
};
function JsonDecoderForUnsignedTypes(lexer, json) {
  AbstractDecoder.call(this);
  this.nz_1 = lexer;
  this.oz_1 = json.lk();
}
protoOf(JsonDecoderForUnsignedTypes).lk = function () {
  return this.oz_1;
};
protoOf(JsonDecoderForUnsignedTypes).nk = function (descriptor) {
  var message = 'unsupported';
  throw IllegalStateException_init_$Create$(toString_0(message));
};
protoOf(JsonDecoderForUnsignedTypes).pj = function () {
  var tmp0 = this.nz_1;
  var tmp$ret$2;
  $l$block: {
    // Inline function 'kotlinx.serialization.json.internal.parseString' call
    var input = tmp0.nx();
    try {
      // Inline function 'kotlin.UInt.toInt' call
      var this_0 = toUInt(input);
      tmp$ret$2 = _UInt___get_data__impl__f0vqqw(this_0);
      break $l$block;
    } catch ($p) {
      if ($p instanceof IllegalArgumentException) {
        var e = $p;
        tmp0.rw("Failed to parse type '" + 'UInt' + "' for input '" + input + "'");
      } else {
        throw $p;
      }
    }
  }
  return tmp$ret$2;
};
protoOf(JsonDecoderForUnsignedTypes).qj = function () {
  var tmp0 = this.nz_1;
  var tmp$ret$2;
  $l$block: {
    // Inline function 'kotlinx.serialization.json.internal.parseString' call
    var input = tmp0.nx();
    try {
      // Inline function 'kotlin.ULong.toLong' call
      var this_0 = toULong(input);
      tmp$ret$2 = _ULong___get_data__impl__fggpzb(this_0);
      break $l$block;
    } catch ($p) {
      if ($p instanceof IllegalArgumentException) {
        var e = $p;
        tmp0.rw("Failed to parse type '" + 'ULong' + "' for input '" + input + "'");
      } else {
        throw $p;
      }
    }
  }
  return tmp$ret$2;
};
protoOf(JsonDecoderForUnsignedTypes).nj = function () {
  var tmp0 = this.nz_1;
  var tmp$ret$2;
  $l$block: {
    // Inline function 'kotlinx.serialization.json.internal.parseString' call
    var input = tmp0.nx();
    try {
      // Inline function 'kotlin.UByte.toByte' call
      var this_0 = toUByte(input);
      tmp$ret$2 = _UByte___get_data__impl__jof9qr(this_0);
      break $l$block;
    } catch ($p) {
      if ($p instanceof IllegalArgumentException) {
        var e = $p;
        tmp0.rw("Failed to parse type '" + 'UByte' + "' for input '" + input + "'");
      } else {
        throw $p;
      }
    }
  }
  return tmp$ret$2;
};
protoOf(JsonDecoderForUnsignedTypes).oj = function () {
  var tmp0 = this.nz_1;
  var tmp$ret$2;
  $l$block: {
    // Inline function 'kotlinx.serialization.json.internal.parseString' call
    var input = tmp0.nx();
    try {
      // Inline function 'kotlin.UShort.toShort' call
      var this_0 = toUShort(input);
      tmp$ret$2 = _UShort___get_data__impl__g0245(this_0);
      break $l$block;
    } catch ($p) {
      if ($p instanceof IllegalArgumentException) {
        var e = $p;
        tmp0.rw("Failed to parse type '" + 'UShort' + "' for input '" + input + "'");
      } else {
        throw $p;
      }
    }
  }
  return tmp$ret$2;
};
function get_unsignedNumberDescriptors() {
  _init_properties_StreamingJsonEncoder_kt__pn1bsi();
  return unsignedNumberDescriptors;
}
var unsignedNumberDescriptors;
function get_isUnsignedNumber(_this__u8e3s4) {
  _init_properties_StreamingJsonEncoder_kt__pn1bsi();
  return _this__u8e3s4.bi() && get_unsignedNumberDescriptors().l(_this__u8e3s4);
}
var properties_initialized_StreamingJsonEncoder_kt_6ifwwk;
function _init_properties_StreamingJsonEncoder_kt__pn1bsi() {
  if (!properties_initialized_StreamingJsonEncoder_kt_6ifwwk) {
    properties_initialized_StreamingJsonEncoder_kt_6ifwwk = true;
    unsignedNumberDescriptors = setOf([serializer_0(Companion_getInstance()).qh(), serializer_1(Companion_getInstance_0()).qh(), serializer_2(Companion_getInstance_1()).qh(), serializer_3(Companion_getInstance_2()).qh()]);
  }
}
function get_ESCAPE_STRINGS() {
  _init_properties_StringOps_kt__fcy1db();
  return ESCAPE_STRINGS;
}
var ESCAPE_STRINGS;
var ESCAPE_MARKERS;
function toHexChar(i) {
  _init_properties_StringOps_kt__fcy1db();
  var d = i & 15;
  var tmp;
  if (d < 10) {
    // Inline function 'kotlin.code' call
    var this_0 = _Char___init__impl__6a9atx(48);
    var tmp$ret$0 = Char__toInt_impl_vasixd(this_0);
    tmp = numberToChar(d + tmp$ret$0 | 0);
  } else {
    var tmp_0 = d - 10 | 0;
    // Inline function 'kotlin.code' call
    var this_1 = _Char___init__impl__6a9atx(97);
    var tmp$ret$1 = Char__toInt_impl_vasixd(this_1);
    tmp = numberToChar(tmp_0 + tmp$ret$1 | 0);
  }
  return tmp;
}
function printQuoted(_this__u8e3s4, value) {
  _init_properties_StringOps_kt__fcy1db();
  _this__u8e3s4.l7(_Char___init__impl__6a9atx(34));
  var lastPos = 0;
  var inductionVariable = 0;
  var last = charSequenceLength(value) - 1 | 0;
  if (inductionVariable <= last)
    do {
      var i = inductionVariable;
      inductionVariable = inductionVariable + 1 | 0;
      // Inline function 'kotlin.code' call
      var this_0 = charSequenceGet(value, i);
      var c = Char__toInt_impl_vasixd(this_0);
      if (c < get_ESCAPE_STRINGS().length && !(get_ESCAPE_STRINGS()[c] == null)) {
        _this__u8e3s4.z9(value, lastPos, i);
        _this__u8e3s4.k7(get_ESCAPE_STRINGS()[c]);
        lastPos = i + 1 | 0;
      }
    }
     while (inductionVariable <= last);
  if (!(lastPos === 0))
    _this__u8e3s4.z9(value, lastPos, value.length);
  else
    _this__u8e3s4.k7(value);
  _this__u8e3s4.l7(_Char___init__impl__6a9atx(34));
}
function toBooleanStrictOrNull(_this__u8e3s4) {
  _init_properties_StringOps_kt__fcy1db();
  return equals_0(_this__u8e3s4, 'true', true) ? true : equals_0(_this__u8e3s4, 'false', true) ? false : null;
}
var properties_initialized_StringOps_kt_wzaea7;
function _init_properties_StringOps_kt__fcy1db() {
  if (!properties_initialized_StringOps_kt_wzaea7) {
    properties_initialized_StringOps_kt_wzaea7 = true;
    // Inline function 'kotlin.arrayOfNulls' call
    // Inline function 'kotlin.apply' call
    var this_0 = Array(93);
    var inductionVariable = 0;
    if (inductionVariable <= 31)
      do {
        var c = inductionVariable;
        inductionVariable = inductionVariable + 1 | 0;
        var c1 = toHexChar(c >> 12);
        var c2 = toHexChar(c >> 8);
        var c3 = toHexChar(c >> 4);
        var c4 = toHexChar(c);
        this_0[c] = '\\u' + toString_1(c1) + toString_1(c2) + toString_1(c3) + toString_1(c4);
      }
       while (inductionVariable <= 31);
    // Inline function 'kotlin.code' call
    var this_1 = _Char___init__impl__6a9atx(34);
    this_0[Char__toInt_impl_vasixd(this_1)] = '\\"';
    // Inline function 'kotlin.code' call
    var this_2 = _Char___init__impl__6a9atx(92);
    this_0[Char__toInt_impl_vasixd(this_2)] = '\\\\';
    // Inline function 'kotlin.code' call
    var this_3 = _Char___init__impl__6a9atx(9);
    this_0[Char__toInt_impl_vasixd(this_3)] = '\\t';
    // Inline function 'kotlin.code' call
    var this_4 = _Char___init__impl__6a9atx(8);
    this_0[Char__toInt_impl_vasixd(this_4)] = '\\b';
    // Inline function 'kotlin.code' call
    var this_5 = _Char___init__impl__6a9atx(10);
    this_0[Char__toInt_impl_vasixd(this_5)] = '\\n';
    // Inline function 'kotlin.code' call
    var this_6 = _Char___init__impl__6a9atx(13);
    this_0[Char__toInt_impl_vasixd(this_6)] = '\\r';
    this_0[12] = '\\f';
    ESCAPE_STRINGS = this_0;
    // Inline function 'kotlin.apply' call
    var this_7 = new Int8Array(93);
    var inductionVariable_0 = 0;
    if (inductionVariable_0 <= 31)
      do {
        var c_0 = inductionVariable_0;
        inductionVariable_0 = inductionVariable_0 + 1 | 0;
        this_7[c_0] = 1;
      }
       while (inductionVariable_0 <= 31);
    // Inline function 'kotlin.code' call
    var this_8 = _Char___init__impl__6a9atx(34);
    var tmp = Char__toInt_impl_vasixd(this_8);
    // Inline function 'kotlin.code' call
    var this_9 = _Char___init__impl__6a9atx(34);
    var tmp$ret$1 = Char__toInt_impl_vasixd(this_9);
    this_7[tmp] = toByte(tmp$ret$1);
    // Inline function 'kotlin.code' call
    var this_10 = _Char___init__impl__6a9atx(92);
    var tmp_0 = Char__toInt_impl_vasixd(this_10);
    // Inline function 'kotlin.code' call
    var this_11 = _Char___init__impl__6a9atx(92);
    var tmp$ret$3 = Char__toInt_impl_vasixd(this_11);
    this_7[tmp_0] = toByte(tmp$ret$3);
    // Inline function 'kotlin.code' call
    var this_12 = _Char___init__impl__6a9atx(9);
    var tmp_1 = Char__toInt_impl_vasixd(this_12);
    // Inline function 'kotlin.code' call
    var this_13 = _Char___init__impl__6a9atx(116);
    var tmp$ret$5 = Char__toInt_impl_vasixd(this_13);
    this_7[tmp_1] = toByte(tmp$ret$5);
    // Inline function 'kotlin.code' call
    var this_14 = _Char___init__impl__6a9atx(8);
    var tmp_2 = Char__toInt_impl_vasixd(this_14);
    // Inline function 'kotlin.code' call
    var this_15 = _Char___init__impl__6a9atx(98);
    var tmp$ret$7 = Char__toInt_impl_vasixd(this_15);
    this_7[tmp_2] = toByte(tmp$ret$7);
    // Inline function 'kotlin.code' call
    var this_16 = _Char___init__impl__6a9atx(10);
    var tmp_3 = Char__toInt_impl_vasixd(this_16);
    // Inline function 'kotlin.code' call
    var this_17 = _Char___init__impl__6a9atx(110);
    var tmp$ret$9 = Char__toInt_impl_vasixd(this_17);
    this_7[tmp_3] = toByte(tmp$ret$9);
    // Inline function 'kotlin.code' call
    var this_18 = _Char___init__impl__6a9atx(13);
    var tmp_4 = Char__toInt_impl_vasixd(this_18);
    // Inline function 'kotlin.code' call
    var this_19 = _Char___init__impl__6a9atx(114);
    var tmp$ret$11 = Char__toInt_impl_vasixd(this_19);
    this_7[tmp_4] = toByte(tmp$ret$11);
    // Inline function 'kotlin.code' call
    var this_20 = _Char___init__impl__6a9atx(102);
    var tmp$ret$12 = Char__toInt_impl_vasixd(this_20);
    this_7[12] = toByte(tmp$ret$12);
    ESCAPE_MARKERS = this_7;
  }
}
function unparsedPrimitive($this, literal, primitive, tag) {
  var type = startsWith(primitive, 'i') ? 'an ' + primitive : 'a ' + primitive;
  throw JsonDecodingException_0(-1, "Failed to parse literal '" + literal.toString() + "' as " + type + ' value at element: ' + $this.vz(tag), toString_0($this.wz()));
}
function AbstractJsonTreeDecoder(json, value, polymorphicDiscriminator) {
  polymorphicDiscriminator = polymorphicDiscriminator === VOID ? null : polymorphicDiscriminator;
  NamedValueDecoder.call(this);
  this.rz_1 = json;
  this.sz_1 = value;
  this.tz_1 = polymorphicDiscriminator;
  this.uz_1 = this.iv().zt_1;
}
protoOf(AbstractJsonTreeDecoder).iv = function () {
  return this.rz_1;
};
protoOf(AbstractJsonTreeDecoder).s1 = function () {
  return this.sz_1;
};
protoOf(AbstractJsonTreeDecoder).lk = function () {
  return this.iv().lk();
};
protoOf(AbstractJsonTreeDecoder).wz = function () {
  var tmp0_safe_receiver = this.ss();
  var tmp;
  if (tmp0_safe_receiver == null) {
    tmp = null;
  } else {
    // Inline function 'kotlin.let' call
    tmp = this.xz(tmp0_safe_receiver);
  }
  var tmp1_elvis_lhs = tmp;
  return tmp1_elvis_lhs == null ? this.s1() : tmp1_elvis_lhs;
};
protoOf(AbstractJsonTreeDecoder).vz = function (currentTag) {
  return this.us() + ('.' + currentTag);
};
protoOf(AbstractJsonTreeDecoder).jv = function () {
  return this.wz();
};
protoOf(AbstractJsonTreeDecoder).xj = function (deserializer) {
  var tmp$ret$0;
  $l$block: {
    // Inline function 'kotlinx.serialization.json.internal.decodeSerializableValuePolymorphic' call
    var tmp;
    if (!(deserializer instanceof AbstractPolymorphicSerializer)) {
      tmp = true;
    } else {
      tmp = this.iv().zt_1.zu_1;
    }
    if (tmp) {
      tmp$ret$0 = deserializer.rh(this);
      break $l$block;
    }
    var discriminator = classDiscriminator(deserializer.qh(), this.iv());
    var tmp0 = this.jv();
    // Inline function 'kotlinx.serialization.json.internal.cast' call
    var serialName = deserializer.qh().yh();
    if (!(tmp0 instanceof JsonObject)) {
      var tmp_0 = getKClass(JsonObject).v8();
      var tmp_1 = getKClassFromExpression(tmp0).v8();
      var tmp$ret$1 = this.us();
      throw JsonDecodingException_0(-1, 'Expected ' + tmp_0 + ', but had ' + tmp_1 + ' as the serialized body of ' + serialName + ' at element: ' + tmp$ret$1, toString_0(tmp0));
    }
    var jsonTree = tmp0;
    var tmp0_safe_receiver = jsonTree.db(discriminator);
    var tmp1_safe_receiver = tmp0_safe_receiver == null ? null : get_jsonPrimitive(tmp0_safe_receiver);
    var type = tmp1_safe_receiver == null ? null : get_contentOrNull(tmp1_safe_receiver);
    var tmp_2;
    try {
      tmp_2 = findPolymorphicSerializer(deserializer, this, type);
    } catch ($p) {
      var tmp_3;
      if ($p instanceof SerializationException) {
        var it = $p;
        throw JsonDecodingException_0(-1, ensureNotNull(it.message), jsonTree.toString());
      } else {
        throw $p;
      }
    }
    var tmp_4 = tmp_2;
    var actualSerializer = isInterface(tmp_4, DeserializationStrategy) ? tmp_4 : THROW_CCE();
    tmp$ret$0 = readPolymorphicJson(this.iv(), discriminator, jsonTree, actualSerializer);
  }
  return tmp$ret$0;
};
protoOf(AbstractJsonTreeDecoder).ts = function (parentName, childName) {
  return childName;
};
protoOf(AbstractJsonTreeDecoder).yj = function (descriptor) {
  var currentObject = this.wz();
  var tmp0_subject = descriptor.zh();
  var tmp;
  var tmp_0;
  if (equals(tmp0_subject, LIST_getInstance())) {
    tmp_0 = true;
  } else {
    tmp_0 = tmp0_subject instanceof PolymorphicKind;
  }
  if (tmp_0) {
    var tmp_1 = this.iv();
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.cast' call
    // Inline function 'kotlinx.serialization.json.internal.cast' call
    var serialName = descriptor.yh();
    if (!(currentObject instanceof JsonArray)) {
      var tmp_2 = getKClass(JsonArray).v8();
      var tmp_3 = getKClassFromExpression(currentObject).v8();
      var tmp$ret$0 = this.us();
      throw JsonDecodingException_0(-1, 'Expected ' + tmp_2 + ', but had ' + tmp_3 + ' as the serialized body of ' + serialName + ' at element: ' + tmp$ret$0, toString_0(currentObject));
    }
    tmp = new JsonTreeListDecoder(tmp_1, currentObject);
  } else {
    if (equals(tmp0_subject, MAP_getInstance())) {
      // Inline function 'kotlinx.serialization.json.internal.selectMapMode' call
      var this_0 = this.iv();
      var keyDescriptor = carrierDescriptor(descriptor.hi(0), this_0.lk());
      var keyKind = keyDescriptor.zh();
      var tmp_4;
      var tmp_5;
      if (keyKind instanceof PrimitiveKind) {
        tmp_5 = true;
      } else {
        tmp_5 = equals(keyKind, ENUM_getInstance());
      }
      if (tmp_5) {
        var tmp_6 = this.iv();
        // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.cast' call
        // Inline function 'kotlinx.serialization.json.internal.cast' call
        var serialName_0 = descriptor.yh();
        if (!(currentObject instanceof JsonObject)) {
          var tmp_7 = getKClass(JsonObject).v8();
          var tmp_8 = getKClassFromExpression(currentObject).v8();
          var tmp$ret$3 = this.us();
          throw JsonDecodingException_0(-1, 'Expected ' + tmp_7 + ', but had ' + tmp_8 + ' as the serialized body of ' + serialName_0 + ' at element: ' + tmp$ret$3, toString_0(currentObject));
        }
        tmp_4 = new JsonTreeMapDecoder(tmp_6, currentObject);
      } else {
        if (this_0.zt_1.uu_1) {
          var tmp_9 = this.iv();
          // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.cast' call
          // Inline function 'kotlinx.serialization.json.internal.cast' call
          var serialName_1 = descriptor.yh();
          if (!(currentObject instanceof JsonArray)) {
            var tmp_10 = getKClass(JsonArray).v8();
            var tmp_11 = getKClassFromExpression(currentObject).v8();
            var tmp$ret$7 = this.us();
            throw JsonDecodingException_0(-1, 'Expected ' + tmp_10 + ', but had ' + tmp_11 + ' as the serialized body of ' + serialName_1 + ' at element: ' + tmp$ret$7, toString_0(currentObject));
          }
          tmp_4 = new JsonTreeListDecoder(tmp_9, currentObject);
        } else {
          throw InvalidKeyKindException(keyDescriptor);
        }
      }
      tmp = tmp_4;
    } else {
      var tmp_12 = this.iv();
      // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.cast' call
      // Inline function 'kotlinx.serialization.json.internal.cast' call
      var serialName_2 = descriptor.yh();
      if (!(currentObject instanceof JsonObject)) {
        var tmp_13 = getKClass(JsonObject).v8();
        var tmp_14 = getKClassFromExpression(currentObject).v8();
        var tmp$ret$12 = this.us();
        throw JsonDecodingException_0(-1, 'Expected ' + tmp_13 + ', but had ' + tmp_14 + ' as the serialized body of ' + serialName_2 + ' at element: ' + tmp$ret$12, toString_0(currentObject));
      }
      tmp = new JsonTreeDecoder(tmp_12, currentObject, this.tz_1);
    }
  }
  return tmp;
};
protoOf(AbstractJsonTreeDecoder).zj = function (descriptor) {
};
protoOf(AbstractJsonTreeDecoder).kj = function () {
  var tmp = this.wz();
  return !(tmp instanceof JsonNull);
};
protoOf(AbstractJsonTreeDecoder).yz = function (tag) {
  return !(this.xz(tag) === JsonNull_getInstance());
};
protoOf(AbstractJsonTreeDecoder).ws = function (tag) {
  return this.yz((!(tag == null) ? typeof tag === 'string' : false) ? tag : THROW_CCE());
};
protoOf(AbstractJsonTreeDecoder).zz = function (tag) {
  var tmp$ret$4;
  $l$block: {
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.getPrimitiveValue' call
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.cast' call
    // Inline function 'kotlinx.serialization.json.internal.cast' call
    var value = this.xz(tag);
    if (!(value instanceof JsonPrimitive)) {
      var tmp = getKClass(JsonPrimitive).v8();
      var tmp_0 = getKClassFromExpression(value).v8();
      var tmp$ret$0 = this.vz(tag);
      throw JsonDecodingException_0(-1, 'Expected ' + tmp + ', but had ' + tmp_0 + ' as the serialized body of ' + 'boolean' + ' at element: ' + tmp$ret$0, toString_0(value));
    }
    var literal = value;
    try {
      var tmp0_elvis_lhs = get_booleanOrNull(literal);
      var tmp_1;
      if (tmp0_elvis_lhs == null) {
        unparsedPrimitive(this, literal, 'boolean', tag);
      } else {
        tmp_1 = tmp0_elvis_lhs;
      }
      tmp$ret$4 = tmp_1;
      break $l$block;
    } catch ($p) {
      if ($p instanceof IllegalArgumentException) {
        var e = $p;
        unparsedPrimitive(this, literal, 'boolean', tag);
      } else {
        throw $p;
      }
    }
  }
  return tmp$ret$4;
};
protoOf(AbstractJsonTreeDecoder).xs = function (tag) {
  return this.zz((!(tag == null) ? typeof tag === 'string' : false) ? tag : THROW_CCE());
};
protoOf(AbstractJsonTreeDecoder).a10 = function (tag) {
  var tmp$ret$4;
  $l$block: {
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.getPrimitiveValue' call
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.cast' call
    // Inline function 'kotlinx.serialization.json.internal.cast' call
    var value = this.xz(tag);
    if (!(value instanceof JsonPrimitive)) {
      var tmp = getKClass(JsonPrimitive).v8();
      var tmp_0 = getKClassFromExpression(value).v8();
      var tmp$ret$0 = this.vz(tag);
      throw JsonDecodingException_0(-1, 'Expected ' + tmp + ', but had ' + tmp_0 + ' as the serialized body of ' + 'byte' + ' at element: ' + tmp$ret$0, toString_0(value));
    }
    var literal = value;
    try {
      var result = get_int(literal);
      var tmp0_elvis_lhs = (-128 <= result ? result <= 127 : false) ? toByte(result) : null;
      var tmp_1;
      if (tmp0_elvis_lhs == null) {
        unparsedPrimitive(this, literal, 'byte', tag);
      } else {
        tmp_1 = tmp0_elvis_lhs;
      }
      tmp$ret$4 = tmp_1;
      break $l$block;
    } catch ($p) {
      if ($p instanceof IllegalArgumentException) {
        var e = $p;
        unparsedPrimitive(this, literal, 'byte', tag);
      } else {
        throw $p;
      }
    }
  }
  return tmp$ret$4;
};
protoOf(AbstractJsonTreeDecoder).ys = function (tag) {
  return this.a10((!(tag == null) ? typeof tag === 'string' : false) ? tag : THROW_CCE());
};
protoOf(AbstractJsonTreeDecoder).b10 = function (tag) {
  var tmp$ret$4;
  $l$block: {
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.getPrimitiveValue' call
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.cast' call
    // Inline function 'kotlinx.serialization.json.internal.cast' call
    var value = this.xz(tag);
    if (!(value instanceof JsonPrimitive)) {
      var tmp = getKClass(JsonPrimitive).v8();
      var tmp_0 = getKClassFromExpression(value).v8();
      var tmp$ret$0 = this.vz(tag);
      throw JsonDecodingException_0(-1, 'Expected ' + tmp + ', but had ' + tmp_0 + ' as the serialized body of ' + 'short' + ' at element: ' + tmp$ret$0, toString_0(value));
    }
    var literal = value;
    try {
      var result = get_int(literal);
      var tmp0_elvis_lhs = (-32768 <= result ? result <= 32767 : false) ? toShort(result) : null;
      var tmp_1;
      if (tmp0_elvis_lhs == null) {
        unparsedPrimitive(this, literal, 'short', tag);
      } else {
        tmp_1 = tmp0_elvis_lhs;
      }
      tmp$ret$4 = tmp_1;
      break $l$block;
    } catch ($p) {
      if ($p instanceof IllegalArgumentException) {
        var e = $p;
        unparsedPrimitive(this, literal, 'short', tag);
      } else {
        throw $p;
      }
    }
  }
  return tmp$ret$4;
};
protoOf(AbstractJsonTreeDecoder).zs = function (tag) {
  return this.b10((!(tag == null) ? typeof tag === 'string' : false) ? tag : THROW_CCE());
};
protoOf(AbstractJsonTreeDecoder).c10 = function (tag) {
  var tmp$ret$4;
  $l$block: {
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.getPrimitiveValue' call
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.cast' call
    // Inline function 'kotlinx.serialization.json.internal.cast' call
    var value = this.xz(tag);
    if (!(value instanceof JsonPrimitive)) {
      var tmp = getKClass(JsonPrimitive).v8();
      var tmp_0 = getKClassFromExpression(value).v8();
      var tmp$ret$0 = this.vz(tag);
      throw JsonDecodingException_0(-1, 'Expected ' + tmp + ', but had ' + tmp_0 + ' as the serialized body of ' + 'int' + ' at element: ' + tmp$ret$0, toString_0(value));
    }
    var literal = value;
    try {
      var tmp0_elvis_lhs = get_int(literal);
      var tmp_1;
      if (tmp0_elvis_lhs == null) {
        unparsedPrimitive(this, literal, 'int', tag);
      } else {
        tmp_1 = tmp0_elvis_lhs;
      }
      tmp$ret$4 = tmp_1;
      break $l$block;
    } catch ($p) {
      if ($p instanceof IllegalArgumentException) {
        var e = $p;
        unparsedPrimitive(this, literal, 'int', tag);
      } else {
        throw $p;
      }
    }
  }
  return tmp$ret$4;
};
protoOf(AbstractJsonTreeDecoder).at = function (tag) {
  return this.c10((!(tag == null) ? typeof tag === 'string' : false) ? tag : THROW_CCE());
};
protoOf(AbstractJsonTreeDecoder).d10 = function (tag) {
  var tmp$ret$4;
  $l$block: {
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.getPrimitiveValue' call
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.cast' call
    // Inline function 'kotlinx.serialization.json.internal.cast' call
    var value = this.xz(tag);
    if (!(value instanceof JsonPrimitive)) {
      var tmp = getKClass(JsonPrimitive).v8();
      var tmp_0 = getKClassFromExpression(value).v8();
      var tmp$ret$0 = this.vz(tag);
      throw JsonDecodingException_0(-1, 'Expected ' + tmp + ', but had ' + tmp_0 + ' as the serialized body of ' + 'long' + ' at element: ' + tmp$ret$0, toString_0(value));
    }
    var literal = value;
    try {
      var tmp0_elvis_lhs = get_long(literal);
      var tmp_1;
      if (tmp0_elvis_lhs == null) {
        unparsedPrimitive(this, literal, 'long', tag);
      } else {
        tmp_1 = tmp0_elvis_lhs;
      }
      tmp$ret$4 = tmp_1;
      break $l$block;
    } catch ($p) {
      if ($p instanceof IllegalArgumentException) {
        var e = $p;
        unparsedPrimitive(this, literal, 'long', tag);
      } else {
        throw $p;
      }
    }
  }
  return tmp$ret$4;
};
protoOf(AbstractJsonTreeDecoder).bt = function (tag) {
  return this.d10((!(tag == null) ? typeof tag === 'string' : false) ? tag : THROW_CCE());
};
protoOf(AbstractJsonTreeDecoder).e10 = function (tag) {
  var tmp$ret$4;
  $l$block: {
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.getPrimitiveValue' call
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.cast' call
    // Inline function 'kotlinx.serialization.json.internal.cast' call
    var value = this.xz(tag);
    if (!(value instanceof JsonPrimitive)) {
      var tmp = getKClass(JsonPrimitive).v8();
      var tmp_0 = getKClassFromExpression(value).v8();
      var tmp$ret$0 = this.vz(tag);
      throw JsonDecodingException_0(-1, 'Expected ' + tmp + ', but had ' + tmp_0 + ' as the serialized body of ' + 'float' + ' at element: ' + tmp$ret$0, toString_0(value));
    }
    var literal = value;
    try {
      var tmp0_elvis_lhs = get_float(literal);
      var tmp_1;
      if (tmp0_elvis_lhs == null) {
        unparsedPrimitive(this, literal, 'float', tag);
      } else {
        tmp_1 = tmp0_elvis_lhs;
      }
      tmp$ret$4 = tmp_1;
      break $l$block;
    } catch ($p) {
      if ($p instanceof IllegalArgumentException) {
        var e = $p;
        unparsedPrimitive(this, literal, 'float', tag);
      } else {
        throw $p;
      }
    }
  }
  var result = tmp$ret$4;
  var specialFp = this.iv().zt_1.bv_1;
  if (specialFp || isFinite(result))
    return result;
  throw InvalidFloatingPointDecoded(result, tag, toString_0(this.wz()));
};
protoOf(AbstractJsonTreeDecoder).ct = function (tag) {
  return this.e10((!(tag == null) ? typeof tag === 'string' : false) ? tag : THROW_CCE());
};
protoOf(AbstractJsonTreeDecoder).f10 = function (tag) {
  var tmp$ret$4;
  $l$block: {
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.getPrimitiveValue' call
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.cast' call
    // Inline function 'kotlinx.serialization.json.internal.cast' call
    var value = this.xz(tag);
    if (!(value instanceof JsonPrimitive)) {
      var tmp = getKClass(JsonPrimitive).v8();
      var tmp_0 = getKClassFromExpression(value).v8();
      var tmp$ret$0 = this.vz(tag);
      throw JsonDecodingException_0(-1, 'Expected ' + tmp + ', but had ' + tmp_0 + ' as the serialized body of ' + 'double' + ' at element: ' + tmp$ret$0, toString_0(value));
    }
    var literal = value;
    try {
      var tmp0_elvis_lhs = get_double(literal);
      var tmp_1;
      if (tmp0_elvis_lhs == null) {
        unparsedPrimitive(this, literal, 'double', tag);
      } else {
        tmp_1 = tmp0_elvis_lhs;
      }
      tmp$ret$4 = tmp_1;
      break $l$block;
    } catch ($p) {
      if ($p instanceof IllegalArgumentException) {
        var e = $p;
        unparsedPrimitive(this, literal, 'double', tag);
      } else {
        throw $p;
      }
    }
  }
  var result = tmp$ret$4;
  var specialFp = this.iv().zt_1.bv_1;
  if (specialFp || isFinite_0(result))
    return result;
  throw InvalidFloatingPointDecoded(result, tag, toString_0(this.wz()));
};
protoOf(AbstractJsonTreeDecoder).dt = function (tag) {
  return this.f10((!(tag == null) ? typeof tag === 'string' : false) ? tag : THROW_CCE());
};
protoOf(AbstractJsonTreeDecoder).g10 = function (tag) {
  var tmp$ret$4;
  $l$block: {
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.getPrimitiveValue' call
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.cast' call
    // Inline function 'kotlinx.serialization.json.internal.cast' call
    var value = this.xz(tag);
    if (!(value instanceof JsonPrimitive)) {
      var tmp = getKClass(JsonPrimitive).v8();
      var tmp_0 = getKClassFromExpression(value).v8();
      var tmp$ret$0 = this.vz(tag);
      throw JsonDecodingException_0(-1, 'Expected ' + tmp + ', but had ' + tmp_0 + ' as the serialized body of ' + 'char' + ' at element: ' + tmp$ret$0, toString_0(value));
    }
    var literal = value;
    try {
      var tmp0_elvis_lhs = new Char(single(literal.nv()));
      var tmp_1;
      if (tmp0_elvis_lhs == null) {
        unparsedPrimitive(this, literal, 'char', tag);
      } else {
        tmp_1 = tmp0_elvis_lhs;
      }
      tmp$ret$4 = tmp_1.d1_1;
      break $l$block;
    } catch ($p) {
      if ($p instanceof IllegalArgumentException) {
        var e = $p;
        unparsedPrimitive(this, literal, 'char', tag);
      } else {
        throw $p;
      }
    }
  }
  return tmp$ret$4;
};
protoOf(AbstractJsonTreeDecoder).et = function (tag) {
  return this.g10((!(tag == null) ? typeof tag === 'string' : false) ? tag : THROW_CCE());
};
protoOf(AbstractJsonTreeDecoder).h10 = function (tag) {
  // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.cast' call
  // Inline function 'kotlinx.serialization.json.internal.cast' call
  var value = this.xz(tag);
  if (!(value instanceof JsonPrimitive)) {
    var tmp = getKClass(JsonPrimitive).v8();
    var tmp_0 = getKClassFromExpression(value).v8();
    var tmp$ret$0 = this.vz(tag);
    throw JsonDecodingException_0(-1, 'Expected ' + tmp + ', but had ' + tmp_0 + ' as the serialized body of ' + 'string' + ' at element: ' + tmp$ret$0, toString_0(value));
  }
  var value_0 = value;
  if (!(value_0 instanceof JsonLiteral))
    throw JsonDecodingException_0(-1, "Expected string value for a non-null key '" + tag + "', got null literal instead at element: " + this.vz(tag), toString_0(this.wz()));
  if (!value_0.tv_1 && !this.iv().zt_1.tu_1) {
    throw JsonDecodingException_0(-1, "String literal for key '" + tag + "' should be quoted at element: " + this.vz(tag) + ".\nUse 'isLenient = true' in 'Json {}' builder to accept non-compliant JSON.", toString_0(this.wz()));
  }
  return value_0.vv_1;
};
protoOf(AbstractJsonTreeDecoder).ft = function (tag) {
  return this.h10((!(tag == null) ? typeof tag === 'string' : false) ? tag : THROW_CCE());
};
protoOf(AbstractJsonTreeDecoder).i10 = function (tag, inlineDescriptor) {
  var tmp;
  if (get_isUnsignedNumber(inlineDescriptor)) {
    var tmp_0 = this.iv();
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.getPrimitiveValue' call
    var tmp1 = this.xz(tag);
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.cast' call
    // Inline function 'kotlinx.serialization.json.internal.cast' call
    var serialName = inlineDescriptor.yh();
    if (!(tmp1 instanceof JsonPrimitive)) {
      var tmp_1 = getKClass(JsonPrimitive).v8();
      var tmp_2 = getKClassFromExpression(tmp1).v8();
      var tmp$ret$0 = this.vz(tag);
      throw JsonDecodingException_0(-1, 'Expected ' + tmp_1 + ', but had ' + tmp_2 + ' as the serialized body of ' + serialName + ' at element: ' + tmp$ret$0, toString_0(tmp1));
    }
    var lexer = StringJsonLexer_0(tmp_0, tmp1.nv());
    tmp = new JsonDecoderForUnsignedTypes(lexer, this.iv());
  } else {
    tmp = protoOf(NamedValueDecoder).gt.call(this, tag, inlineDescriptor);
  }
  return tmp;
};
protoOf(AbstractJsonTreeDecoder).gt = function (tag, inlineDescriptor) {
  return this.i10((!(tag == null) ? typeof tag === 'string' : false) ? tag : THROW_CCE(), inlineDescriptor);
};
protoOf(AbstractJsonTreeDecoder).vj = function (descriptor) {
  return !(this.ss() == null) ? protoOf(NamedValueDecoder).vj.call(this, descriptor) : (new JsonPrimitiveDecoder(this.iv(), this.s1(), this.tz_1)).vj(descriptor);
};
function coerceInputValue_0($this, descriptor, index, tag) {
  var tmp0 = $this.iv();
  var tmp$ret$1;
  $l$block_2: {
    // Inline function 'kotlinx.serialization.json.internal.tryCoerceValue' call
    var isOptional = descriptor.ii(index);
    var elementDescriptor = descriptor.hi(index);
    var tmp;
    if (isOptional && !elementDescriptor.ai()) {
      var tmp_0 = $this.xz(tag);
      tmp = tmp_0 instanceof JsonNull;
    } else {
      tmp = false;
    }
    if (tmp) {
      tmp$ret$1 = true;
      break $l$block_2;
    }
    if (equals(elementDescriptor.zh(), ENUM_getInstance())) {
      var tmp_1;
      if (elementDescriptor.ai()) {
        var tmp_2 = $this.xz(tag);
        tmp_1 = tmp_2 instanceof JsonNull;
      } else {
        tmp_1 = false;
      }
      if (tmp_1) {
        tmp$ret$1 = false;
        break $l$block_2;
      }
      var tmp_3 = $this.xz(tag);
      var tmp0_safe_receiver = tmp_3 instanceof JsonPrimitive ? tmp_3 : null;
      var tmp0_elvis_lhs = tmp0_safe_receiver == null ? null : get_contentOrNull(tmp0_safe_receiver);
      var tmp_4;
      if (tmp0_elvis_lhs == null) {
        tmp$ret$1 = false;
        break $l$block_2;
      } else {
        tmp_4 = tmp0_elvis_lhs;
      }
      var enumValue = tmp_4;
      var enumIndex = getJsonNameIndex(elementDescriptor, tmp0, enumValue);
      var coerceToNull = !tmp0.zt_1.wu_1 && elementDescriptor.ai();
      if (enumIndex === -3 && (isOptional || coerceToNull)) {
        tmp$ret$1 = true;
        break $l$block_2;
      }
    }
    tmp$ret$1 = false;
  }
  return tmp$ret$1;
}
function absenceIsNull($this, descriptor, index) {
  $this.s10_1 = (!$this.iv().zt_1.wu_1 && !descriptor.ii(index) && descriptor.hi(index).ai());
  return $this.s10_1;
}
function JsonTreeDecoder(json, value, polymorphicDiscriminator, polyDescriptor) {
  polymorphicDiscriminator = polymorphicDiscriminator === VOID ? null : polymorphicDiscriminator;
  polyDescriptor = polyDescriptor === VOID ? null : polyDescriptor;
  AbstractJsonTreeDecoder.call(this, json, value, polymorphicDiscriminator);
  this.p10_1 = value;
  this.q10_1 = polyDescriptor;
  this.r10_1 = 0;
  this.s10_1 = false;
}
protoOf(JsonTreeDecoder).s1 = function () {
  return this.p10_1;
};
protoOf(JsonTreeDecoder).nk = function (descriptor) {
  while (this.r10_1 < descriptor.ci()) {
    var _unary__edvuaz = this.r10_1;
    this.r10_1 = _unary__edvuaz + 1 | 0;
    var name = this.ns(descriptor, _unary__edvuaz);
    var index = this.r10_1 - 1 | 0;
    this.s10_1 = false;
    var tmp;
    var tmp_0;
    // Inline function 'kotlin.collections.contains' call
    // Inline function 'kotlin.collections.containsKey' call
    var this_0 = this.s1();
    if ((isInterface(this_0, KtMap) ? this_0 : THROW_CCE()).t1(name)) {
      tmp_0 = true;
    } else {
      tmp_0 = absenceIsNull(this, descriptor, index);
    }
    if (tmp_0) {
      tmp = !this.uz_1.yu_1 || !coerceInputValue_0(this, descriptor, index, name);
    } else {
      tmp = false;
    }
    if (tmp) {
      return index;
    }
  }
  return -1;
};
protoOf(JsonTreeDecoder).kj = function () {
  return !this.s10_1 && protoOf(AbstractJsonTreeDecoder).kj.call(this);
};
protoOf(JsonTreeDecoder).os = function (descriptor, index) {
  var strategy = namingStrategy(descriptor, this.iv());
  var baseName = descriptor.ei(index);
  if (strategy == null) {
    if (!this.uz_1.cv_1)
      return baseName;
    if (this.s1().w1().l(baseName))
      return baseName;
  }
  var deserializationNamesMap_0 = deserializationNamesMap(this.iv(), descriptor);
  // Inline function 'kotlin.collections.find' call
  var tmp0 = this.s1().w1();
  var tmp$ret$1;
  $l$block: {
    // Inline function 'kotlin.collections.firstOrNull' call
    var _iterator__ex2g4s = tmp0.f();
    while (_iterator__ex2g4s.g()) {
      var element = _iterator__ex2g4s.h();
      if (deserializationNamesMap_0.v1(element) === index) {
        tmp$ret$1 = element;
        break $l$block;
      }
    }
    tmp$ret$1 = null;
  }
  var tmp0_safe_receiver = tmp$ret$1;
  if (tmp0_safe_receiver == null)
    null;
  else {
    // Inline function 'kotlin.let' call
    return tmp0_safe_receiver;
  }
  var fallbackName = strategy == null ? null : strategy.vw(descriptor, index, baseName);
  return fallbackName == null ? baseName : fallbackName;
};
protoOf(JsonTreeDecoder).xz = function (tag) {
  return getValue(this.s1(), tag);
};
protoOf(JsonTreeDecoder).yj = function (descriptor) {
  if (descriptor === this.q10_1) {
    var tmp = this.iv();
    var tmp1 = this.wz();
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonTreeDecoder.cast' call
    // Inline function 'kotlinx.serialization.json.internal.cast' call
    var serialName = this.q10_1.yh();
    if (!(tmp1 instanceof JsonObject)) {
      var tmp_0 = getKClass(JsonObject).v8();
      var tmp_1 = getKClassFromExpression(tmp1).v8();
      var tmp$ret$0 = this.us();
      throw JsonDecodingException_0(-1, 'Expected ' + tmp_0 + ', but had ' + tmp_1 + ' as the serialized body of ' + serialName + ' at element: ' + tmp$ret$0, toString_0(tmp1));
    }
    return new JsonTreeDecoder(tmp, tmp1, this.tz_1, this.q10_1);
  }
  return protoOf(AbstractJsonTreeDecoder).yj.call(this, descriptor);
};
protoOf(JsonTreeDecoder).zj = function (descriptor) {
  var tmp;
  if (this.uz_1.su_1) {
    tmp = true;
  } else {
    var tmp_0 = descriptor.zh();
    tmp = tmp_0 instanceof PolymorphicKind;
  }
  if (tmp)
    return Unit_instance;
  var strategy = namingStrategy(descriptor, this.iv());
  var tmp_1;
  if (strategy == null && !this.uz_1.cv_1) {
    tmp_1 = jsonCachedSerialNames(descriptor);
  } else if (!(strategy == null)) {
    tmp_1 = deserializationNamesMap(this.iv(), descriptor).w1();
  } else {
    var tmp_2 = jsonCachedSerialNames(descriptor);
    var tmp0_safe_receiver = get_schemaCache(this.iv()).wy(descriptor, get_JsonDeserializationNamesKey());
    // Inline function 'kotlin.collections.orEmpty' call
    var tmp0_elvis_lhs = tmp0_safe_receiver == null ? null : tmp0_safe_receiver.w1();
    var tmp$ret$0 = tmp0_elvis_lhs == null ? emptySet() : tmp0_elvis_lhs;
    tmp_1 = plus_0(tmp_2, tmp$ret$0);
  }
  var names = tmp_1;
  var _iterator__ex2g4s = this.s1().w1().f();
  while (_iterator__ex2g4s.g()) {
    var key = _iterator__ex2g4s.h();
    if (!names.l(key) && !(key === this.tz_1)) {
      throw UnknownKeyException(key, this.s1().toString());
    }
  }
};
function JsonTreeListDecoder(json, value) {
  AbstractJsonTreeDecoder.call(this, json, value);
  this.z10_1 = value;
  this.a11_1 = this.z10_1.i();
  this.b11_1 = -1;
}
protoOf(JsonTreeListDecoder).s1 = function () {
  return this.z10_1;
};
protoOf(JsonTreeListDecoder).os = function (descriptor, index) {
  return index.toString();
};
protoOf(JsonTreeListDecoder).xz = function (tag) {
  return this.z10_1.j(toInt(tag));
};
protoOf(JsonTreeListDecoder).nk = function (descriptor) {
  while (this.b11_1 < (this.a11_1 - 1 | 0)) {
    this.b11_1 = this.b11_1 + 1 | 0;
    return this.b11_1;
  }
  return -1;
};
function JsonPrimitiveDecoder(json, value, polymorphicDiscriminator) {
  polymorphicDiscriminator = polymorphicDiscriminator === VOID ? null : polymorphicDiscriminator;
  AbstractJsonTreeDecoder.call(this, json, value, polymorphicDiscriminator);
  this.i11_1 = value;
  this.ht('primitive');
}
protoOf(JsonPrimitiveDecoder).s1 = function () {
  return this.i11_1;
};
protoOf(JsonPrimitiveDecoder).nk = function (descriptor) {
  return 0;
};
protoOf(JsonPrimitiveDecoder).xz = function (tag) {
  // Inline function 'kotlin.require' call
  if (!(tag === 'primitive')) {
    var message = "This input can only handle primitives with 'primitive' tag";
    throw IllegalArgumentException_init_$Create$(toString_0(message));
  }
  return this.i11_1;
};
function JsonTreeMapDecoder(json, value) {
  JsonTreeDecoder.call(this, json, value);
  this.t11_1 = value;
  this.u11_1 = toList(this.t11_1.w1());
  this.v11_1 = imul(this.u11_1.i(), 2);
  this.w11_1 = -1;
}
protoOf(JsonTreeMapDecoder).s1 = function () {
  return this.t11_1;
};
protoOf(JsonTreeMapDecoder).os = function (descriptor, index) {
  var i = index / 2 | 0;
  return this.u11_1.j(i);
};
protoOf(JsonTreeMapDecoder).nk = function (descriptor) {
  while (this.w11_1 < (this.v11_1 - 1 | 0)) {
    this.w11_1 = this.w11_1 + 1 | 0;
    return this.w11_1;
  }
  return -1;
};
protoOf(JsonTreeMapDecoder).xz = function (tag) {
  return (this.w11_1 % 2 | 0) === 0 ? JsonPrimitive_1(tag) : getValue(this.t11_1, tag);
};
protoOf(JsonTreeMapDecoder).zj = function (descriptor) {
};
function readPolymorphicJson(_this__u8e3s4, discriminator, element, deserializer) {
  return (new JsonTreeDecoder(_this__u8e3s4, element, discriminator, deserializer.qh())).xj(deserializer);
}
var WriteMode_OBJ_instance;
var WriteMode_LIST_instance;
var WriteMode_MAP_instance;
var WriteMode_POLY_OBJ_instance;
var WriteMode_entriesInitialized;
function WriteMode_initEntries() {
  if (WriteMode_entriesInitialized)
    return Unit_instance;
  WriteMode_entriesInitialized = true;
  WriteMode_OBJ_instance = new WriteMode('OBJ', 0, _Char___init__impl__6a9atx(123), _Char___init__impl__6a9atx(125));
  WriteMode_LIST_instance = new WriteMode('LIST', 1, _Char___init__impl__6a9atx(91), _Char___init__impl__6a9atx(93));
  WriteMode_MAP_instance = new WriteMode('MAP', 2, _Char___init__impl__6a9atx(123), _Char___init__impl__6a9atx(125));
  WriteMode_POLY_OBJ_instance = new WriteMode('POLY_OBJ', 3, _Char___init__impl__6a9atx(91), _Char___init__impl__6a9atx(93));
}
function WriteMode(name, ordinal, begin, end) {
  Enum.call(this, name, ordinal);
  this.jz_1 = begin;
  this.kz_1 = end;
}
function switchMode(_this__u8e3s4, desc) {
  var tmp0_subject = desc.zh();
  var tmp;
  if (tmp0_subject instanceof PolymorphicKind) {
    tmp = WriteMode_POLY_OBJ_getInstance();
  } else {
    if (equals(tmp0_subject, LIST_getInstance())) {
      tmp = WriteMode_LIST_getInstance();
    } else {
      if (equals(tmp0_subject, MAP_getInstance())) {
        // Inline function 'kotlinx.serialization.json.internal.selectMapMode' call
        var keyDescriptor = carrierDescriptor(desc.hi(0), _this__u8e3s4.lk());
        var keyKind = keyDescriptor.zh();
        var tmp_0;
        var tmp_1;
        if (keyKind instanceof PrimitiveKind) {
          tmp_1 = true;
        } else {
          tmp_1 = equals(keyKind, ENUM_getInstance());
        }
        if (tmp_1) {
          tmp_0 = WriteMode_MAP_getInstance();
        } else {
          if (_this__u8e3s4.zt_1.uu_1) {
            tmp_0 = WriteMode_LIST_getInstance();
          } else {
            throw InvalidKeyKindException(keyDescriptor);
          }
        }
        tmp = tmp_0;
      } else {
        tmp = WriteMode_OBJ_getInstance();
      }
    }
  }
  return tmp;
}
function carrierDescriptor(_this__u8e3s4, module_0) {
  var tmp;
  if (equals(_this__u8e3s4.zh(), CONTEXTUAL_getInstance())) {
    var tmp0_safe_receiver = getContextualDescriptor(module_0, _this__u8e3s4);
    var tmp1_elvis_lhs = tmp0_safe_receiver == null ? null : carrierDescriptor(tmp0_safe_receiver, module_0);
    tmp = tmp1_elvis_lhs == null ? _this__u8e3s4 : tmp1_elvis_lhs;
  } else if (_this__u8e3s4.bi()) {
    tmp = carrierDescriptor(_this__u8e3s4.hi(0), module_0);
  } else {
    tmp = _this__u8e3s4;
  }
  return tmp;
}
function WriteMode_OBJ_getInstance() {
  WriteMode_initEntries();
  return WriteMode_OBJ_instance;
}
function WriteMode_LIST_getInstance() {
  WriteMode_initEntries();
  return WriteMode_LIST_instance;
}
function WriteMode_MAP_getInstance() {
  WriteMode_initEntries();
  return WriteMode_MAP_instance;
}
function WriteMode_POLY_OBJ_getInstance() {
  WriteMode_initEntries();
  return WriteMode_POLY_OBJ_instance;
}
function appendEscape($this, lastPosition, current) {
  $this.x11(lastPosition, current);
  return appendEsc($this, current + 1 | 0);
}
function decodedString($this, lastPosition, currentPosition) {
  $this.x11(lastPosition, currentPosition);
  var result = $this.pu_1.toString();
  $this.pu_1.fa(0);
  return result;
}
function takePeeked($this) {
  // Inline function 'kotlin.also' call
  var this_0 = ensureNotNull($this.ou_1);
  $this.ou_1 = null;
  return this_0;
}
function wasUnquotedString($this) {
  return !(charSequenceGet($this.y11(), $this.mu_1 - 1 | 0) === _Char___init__impl__6a9atx(34));
}
function appendEsc($this, startPosition) {
  var currentPosition = startPosition;
  currentPosition = $this.z11(currentPosition);
  if (currentPosition === -1) {
    $this.rw('Expected escape sequence to continue, got EOF');
  }
  var tmp = $this.y11();
  var _unary__edvuaz = currentPosition;
  currentPosition = _unary__edvuaz + 1 | 0;
  var currentChar = charSequenceGet(tmp, _unary__edvuaz);
  if (currentChar === _Char___init__impl__6a9atx(117)) {
    return appendHex($this, $this.y11(), currentPosition);
  }
  // Inline function 'kotlin.code' call
  var tmp$ret$0 = Char__toInt_impl_vasixd(currentChar);
  var c = escapeToChar(tmp$ret$0);
  if (c === _Char___init__impl__6a9atx(0)) {
    $this.rw("Invalid escaped char '" + toString_1(currentChar) + "'");
  }
  $this.pu_1.l7(c);
  return currentPosition;
}
function appendHex($this, source, startPos) {
  if ((startPos + 4 | 0) >= charSequenceLength(source)) {
    $this.mu_1 = startPos;
    $this.a12();
    if (($this.mu_1 + 4 | 0) >= charSequenceLength(source)) {
      $this.rw('Unexpected EOF during unicode escape');
    }
    return appendHex($this, source, $this.mu_1);
  }
  $this.pu_1.l7(numberToChar((((fromHexChar($this, source, startPos) << 12) + (fromHexChar($this, source, startPos + 1 | 0) << 8) | 0) + (fromHexChar($this, source, startPos + 2 | 0) << 4) | 0) + fromHexChar($this, source, startPos + 3 | 0) | 0));
  return startPos + 4 | 0;
}
function fromHexChar($this, source, currentPosition) {
  var character = charSequenceGet(source, currentPosition);
  var tmp;
  if (_Char___init__impl__6a9atx(48) <= character ? character <= _Char___init__impl__6a9atx(57) : false) {
    // Inline function 'kotlin.code' call
    var tmp_0 = Char__toInt_impl_vasixd(character);
    // Inline function 'kotlin.code' call
    var this_0 = _Char___init__impl__6a9atx(48);
    tmp = tmp_0 - Char__toInt_impl_vasixd(this_0) | 0;
  } else if (_Char___init__impl__6a9atx(97) <= character ? character <= _Char___init__impl__6a9atx(102) : false) {
    // Inline function 'kotlin.code' call
    var tmp_1 = Char__toInt_impl_vasixd(character);
    // Inline function 'kotlin.code' call
    var this_1 = _Char___init__impl__6a9atx(97);
    tmp = (tmp_1 - Char__toInt_impl_vasixd(this_1) | 0) + 10 | 0;
  } else if (_Char___init__impl__6a9atx(65) <= character ? character <= _Char___init__impl__6a9atx(70) : false) {
    // Inline function 'kotlin.code' call
    var tmp_2 = Char__toInt_impl_vasixd(character);
    // Inline function 'kotlin.code' call
    var this_2 = _Char___init__impl__6a9atx(65);
    tmp = (tmp_2 - Char__toInt_impl_vasixd(this_2) | 0) + 10 | 0;
  } else {
    $this.rw("Invalid toHexChar char '" + toString_1(character) + "' in unicode escape");
  }
  return tmp;
}
function consumeBoolean2($this, start) {
  var current = $this.z11(start);
  if (current >= charSequenceLength($this.y11()) || current === -1) {
    $this.rw('EOF');
  }
  var tmp = $this.y11();
  var _unary__edvuaz = current;
  current = _unary__edvuaz + 1 | 0;
  // Inline function 'kotlin.code' call
  var this_0 = charSequenceGet(tmp, _unary__edvuaz);
  var tmp0_subject = Char__toInt_impl_vasixd(this_0) | 32;
  var tmp_0;
  // Inline function 'kotlin.code' call
  var this_1 = _Char___init__impl__6a9atx(116);
  if (tmp0_subject === Char__toInt_impl_vasixd(this_1)) {
    consumeBooleanLiteral($this, 'rue', current);
    tmp_0 = true;
  } else {
    // Inline function 'kotlin.code' call
    var this_2 = _Char___init__impl__6a9atx(102);
    if (tmp0_subject === Char__toInt_impl_vasixd(this_2)) {
      consumeBooleanLiteral($this, 'alse', current);
      tmp_0 = false;
    } else {
      $this.rw("Expected valid boolean literal prefix, but had '" + $this.nx() + "'");
    }
  }
  return tmp_0;
}
function consumeBooleanLiteral($this, literalSuffix, current) {
  if ((charSequenceLength($this.y11()) - current | 0) < literalSuffix.length) {
    $this.rw('Unexpected end of boolean literal');
  }
  var inductionVariable = 0;
  var last = charSequenceLength(literalSuffix) - 1 | 0;
  if (inductionVariable <= last)
    do {
      var i = inductionVariable;
      inductionVariable = inductionVariable + 1 | 0;
      var expected = charSequenceGet(literalSuffix, i);
      var actual = charSequenceGet($this.y11(), current + i | 0);
      // Inline function 'kotlin.code' call
      var tmp = Char__toInt_impl_vasixd(expected);
      // Inline function 'kotlin.code' call
      if (!(tmp === (Char__toInt_impl_vasixd(actual) | 32))) {
        $this.rw("Expected valid boolean literal prefix, but had '" + $this.nx() + "'");
      }
    }
     while (inductionVariable <= last);
  $this.mu_1 = current + literalSuffix.length | 0;
}
function consumeNumericLiteral$calculateExponent(exponentAccumulator, isExponentPositive) {
  var tmp;
  switch (isExponentPositive) {
    case false:
      // Inline function 'kotlin.math.pow' call

      var x = -exponentAccumulator.x2();
      tmp = Math.pow(10.0, x);
      break;
    case true:
      // Inline function 'kotlin.math.pow' call

      var x_0 = exponentAccumulator.x2();
      tmp = Math.pow(10.0, x_0);
      break;
    default:
      noWhenBranchMatchedException();
      break;
  }
  return tmp;
}
function AbstractJsonLexer() {
  this.mu_1 = 0;
  this.nu_1 = new JsonPath();
  this.ou_1 = null;
  this.pu_1 = StringBuilder_init_$Create$();
}
protoOf(AbstractJsonLexer).a12 = function () {
};
protoOf(AbstractJsonLexer).zy = function () {
  var current = this.b12();
  var source = this.y11();
  if (current >= charSequenceLength(source) || current === -1)
    return false;
  if (charSequenceGet(source, current) === _Char___init__impl__6a9atx(44)) {
    this.mu_1 = this.mu_1 + 1 | 0;
    return true;
  }
  return false;
};
protoOf(AbstractJsonLexer).c12 = function (c) {
  return c === _Char___init__impl__6a9atx(125) || c === _Char___init__impl__6a9atx(93) || (c === _Char___init__impl__6a9atx(58) || c === _Char___init__impl__6a9atx(44)) ? false : true;
};
protoOf(AbstractJsonLexer).qu = function () {
  var nextToken = this.px();
  if (!(nextToken === 10)) {
    this.rw('Expected EOF after parsing, but had ' + toString_1(charSequenceGet(this.y11(), this.mu_1 - 1 | 0)) + ' instead');
  }
};
protoOf(AbstractJsonLexer).jx = function (expected) {
  var token = this.px();
  if (!(token === expected)) {
    this.d12(expected);
  }
  return token;
};
protoOf(AbstractJsonLexer).e12 = function (expected) {
  if (this.mu_1 > 0 && expected === _Char___init__impl__6a9atx(34)) {
    var tmp$ret$1;
    $l$block: {
      // Inline function 'kotlinx.serialization.json.internal.AbstractJsonLexer.withPositionRollback' call
      var snapshot = this.mu_1;
      try {
        this.mu_1 = this.mu_1 - 1 | 0;
        tmp$ret$1 = this.nx();
        break $l$block;
      }finally {
        this.mu_1 = snapshot;
      }
    }
    var inputLiteral = tmp$ret$1;
    if (inputLiteral === 'null') {
      this.qw("Expected string literal but 'null' literal was found", this.mu_1 - 1 | 0, "Use 'coerceInputValues = true' in 'Json {}' builder to coerce nulls if property has a default value.");
    }
  }
  this.d12(charToTokenClass(expected));
};
protoOf(AbstractJsonLexer).f12 = function (expectedToken, wasConsumed) {
  var expected = tokenDescription(expectedToken);
  var position = wasConsumed ? this.mu_1 - 1 | 0 : this.mu_1;
  var s = this.mu_1 === charSequenceLength(this.y11()) || position < 0 ? 'EOF' : toString_1(charSequenceGet(this.y11(), position));
  this.rw('Expected ' + expected + ", but had '" + s + "' instead", position);
};
protoOf(AbstractJsonLexer).d12 = function (expectedToken, wasConsumed, $super) {
  wasConsumed = wasConsumed === VOID ? true : wasConsumed;
  return $super === VOID ? this.f12(expectedToken, wasConsumed) : $super.f12.call(this, expectedToken, wasConsumed);
};
protoOf(AbstractJsonLexer).kx = function () {
  var source = this.y11();
  var cpos = this.mu_1;
  $l$loop_0: while (true) {
    cpos = this.z11(cpos);
    if (cpos === -1)
      break $l$loop_0;
    var ch = charSequenceGet(source, cpos);
    if (ch === _Char___init__impl__6a9atx(32) || ch === _Char___init__impl__6a9atx(10) || ch === _Char___init__impl__6a9atx(13) || ch === _Char___init__impl__6a9atx(9)) {
      cpos = cpos + 1 | 0;
      continue $l$loop_0;
    }
    this.mu_1 = cpos;
    return charToTokenClass(ch);
  }
  this.mu_1 = cpos;
  return 10;
};
protoOf(AbstractJsonLexer).az = function (doConsume) {
  var current = this.b12();
  current = this.z11(current);
  var len = charSequenceLength(this.y11()) - current | 0;
  if (len < 4 || current === -1)
    return false;
  var inductionVariable = 0;
  if (inductionVariable <= 3)
    do {
      var i = inductionVariable;
      inductionVariable = inductionVariable + 1 | 0;
      if (!(charSequenceGet('null', i) === charSequenceGet(this.y11(), current + i | 0)))
        return false;
    }
     while (inductionVariable <= 3);
  if (len > 4 && charToTokenClass(charSequenceGet(this.y11(), current + 4 | 0)) === 0)
    return false;
  if (doConsume) {
    this.mu_1 = current + 4 | 0;
  }
  return true;
};
protoOf(AbstractJsonLexer).lz = function (doConsume, $super) {
  doConsume = doConsume === VOID ? true : doConsume;
  return $super === VOID ? this.az(doConsume) : $super.az.call(this, doConsume);
};
protoOf(AbstractJsonLexer).bz = function (isLenient) {
  var token = this.kx();
  var tmp;
  if (isLenient) {
    if (!(token === 1) && !(token === 0))
      return null;
    tmp = this.nx();
  } else {
    if (!(token === 1))
      return null;
    tmp = this.mx();
  }
  var string = tmp;
  this.ou_1 = string;
  return string;
};
protoOf(AbstractJsonLexer).g12 = function () {
  this.ou_1 = null;
};
protoOf(AbstractJsonLexer).h12 = function (startPos, endPos) {
  // Inline function 'kotlin.text.substring' call
  var this_0 = this.y11();
  return toString_0(charSequenceSubSequence(this_0, startPos, endPos));
};
protoOf(AbstractJsonLexer).mx = function () {
  if (!(this.ou_1 == null)) {
    return takePeeked(this);
  }
  return this.ez();
};
protoOf(AbstractJsonLexer).consumeString2 = function (source, startPosition, current) {
  var currentPosition = current;
  var lastPosition = startPosition;
  var char = charSequenceGet(source, currentPosition);
  var usedAppend = false;
  while (!(char === _Char___init__impl__6a9atx(34))) {
    if (char === _Char___init__impl__6a9atx(92)) {
      usedAppend = true;
      currentPosition = this.z11(appendEscape(this, lastPosition, currentPosition));
      if (currentPosition === -1) {
        this.rw('Unexpected EOF', currentPosition);
      }
      lastPosition = currentPosition;
    } else {
      currentPosition = currentPosition + 1 | 0;
      if (currentPosition >= charSequenceLength(source)) {
        usedAppend = true;
        this.x11(lastPosition, currentPosition);
        currentPosition = this.z11(currentPosition);
        if (currentPosition === -1) {
          this.rw('Unexpected EOF', currentPosition);
        }
        lastPosition = currentPosition;
      }
    }
    char = charSequenceGet(source, currentPosition);
  }
  var tmp;
  if (!usedAppend) {
    tmp = this.h12(lastPosition, currentPosition);
  } else {
    tmp = decodedString(this, lastPosition, currentPosition);
  }
  var string = tmp;
  this.mu_1 = currentPosition + 1 | 0;
  return string;
};
protoOf(AbstractJsonLexer).fz = function () {
  var result = this.nx();
  if (result === 'null' && wasUnquotedString(this)) {
    this.rw("Unexpected 'null' value instead of string literal");
  }
  return result;
};
protoOf(AbstractJsonLexer).nx = function () {
  if (!(this.ou_1 == null)) {
    return takePeeked(this);
  }
  var current = this.b12();
  if (current >= charSequenceLength(this.y11()) || current === -1) {
    this.rw('EOF', current);
  }
  var token = charToTokenClass(charSequenceGet(this.y11(), current));
  if (token === 1) {
    return this.mx();
  }
  if (!(token === 0)) {
    this.rw('Expected beginning of the string, but got ' + toString_1(charSequenceGet(this.y11(), current)));
  }
  var usedAppend = false;
  while (charToTokenClass(charSequenceGet(this.y11(), current)) === 0) {
    current = current + 1 | 0;
    if (current >= charSequenceLength(this.y11())) {
      usedAppend = true;
      this.x11(this.mu_1, current);
      var eof = this.z11(current);
      if (eof === -1) {
        this.mu_1 = current;
        return decodedString(this, 0, 0);
      } else {
        current = eof;
      }
    }
  }
  var tmp;
  if (!usedAppend) {
    tmp = this.h12(this.mu_1, current);
  } else {
    tmp = decodedString(this, this.mu_1, current);
  }
  var result = tmp;
  this.mu_1 = current;
  return result;
};
protoOf(AbstractJsonLexer).x11 = function (fromIndex, toIndex) {
  this.pu_1.z9(this.y11(), fromIndex, toIndex);
};
protoOf(AbstractJsonLexer).dz = function (allowLenientStrings) {
  // Inline function 'kotlin.collections.mutableListOf' call
  var tokenStack = ArrayList_init_$Create$();
  var lastToken = this.kx();
  if (!(lastToken === 8) && !(lastToken === 6)) {
    this.nx();
    return Unit_instance;
  }
  $l$loop: while (true) {
    lastToken = this.kx();
    if (lastToken === 1) {
      if (allowLenientStrings)
        this.nx();
      else
        this.ez();
      continue $l$loop;
    }
    var tmp0_subject = lastToken;
    if (tmp0_subject === 8 || tmp0_subject === 6) {
      tokenStack.d(lastToken);
    } else if (tmp0_subject === 9) {
      if (!(last(tokenStack) === 8))
        throw JsonDecodingException_0(this.mu_1, 'found ] instead of } at path: ' + this.nu_1.toString(), this.y11());
      removeLast(tokenStack);
    } else if (tmp0_subject === 7) {
      if (!(last(tokenStack) === 6))
        throw JsonDecodingException_0(this.mu_1, 'found } instead of ] at path: ' + this.nu_1.toString(), this.y11());
      removeLast(tokenStack);
    } else if (tmp0_subject === 10) {
      this.rw('Unexpected end of input due to malformed JSON during ignoring unknown keys');
    }
    this.px();
    if (tokenStack.i() === 0)
      return Unit_instance;
  }
};
protoOf(AbstractJsonLexer).toString = function () {
  return "JsonReader(source='" + toString_0(this.y11()) + "', currentPosition=" + this.mu_1 + ')';
};
protoOf(AbstractJsonLexer).cz = function (key) {
  var processed = this.h12(0, this.mu_1);
  var lastIndexOf_0 = lastIndexOf(processed, key);
  this.qw("Encountered an unknown key '" + key + "'", lastIndexOf_0, "Use 'ignoreUnknownKeys = true' in 'Json {}' builder to ignore unknown keys.");
};
protoOf(AbstractJsonLexer).qw = function (message, position, hint) {
  var tmp;
  // Inline function 'kotlin.text.isEmpty' call
  if (charSequenceLength(hint) === 0) {
    tmp = '';
  } else {
    tmp = '\n' + hint;
  }
  var hintMessage = tmp;
  throw JsonDecodingException_0(position, message + ' at path: ' + this.nu_1.ex() + hintMessage, this.y11());
};
protoOf(AbstractJsonLexer).rw = function (message, position, hint, $super) {
  position = position === VOID ? this.mu_1 : position;
  hint = hint === VOID ? '' : hint;
  return $super === VOID ? this.qw(message, position, hint) : $super.qw.call(this, message, position, hint);
};
protoOf(AbstractJsonLexer).rv = function () {
  var current = this.b12();
  current = this.z11(current);
  if (current >= charSequenceLength(this.y11()) || current === -1) {
    this.rw('EOF');
  }
  var tmp;
  if (charSequenceGet(this.y11(), current) === _Char___init__impl__6a9atx(34)) {
    current = current + 1 | 0;
    if (current === charSequenceLength(this.y11())) {
      this.rw('EOF');
    }
    tmp = true;
  } else {
    tmp = false;
  }
  var hasQuotation = tmp;
  var accumulator = new Long(0, 0);
  var exponentAccumulator = new Long(0, 0);
  var isNegative = false;
  var isExponentPositive = false;
  var hasExponent = false;
  var start = current;
  $l$loop_4: while (!(current === charSequenceLength(this.y11()))) {
    var ch = charSequenceGet(this.y11(), current);
    if ((ch === _Char___init__impl__6a9atx(101) || ch === _Char___init__impl__6a9atx(69)) && !hasExponent) {
      if (current === start) {
        this.rw('Unexpected symbol ' + toString_1(ch) + ' in numeric literal');
      }
      isExponentPositive = true;
      hasExponent = true;
      current = current + 1 | 0;
      continue $l$loop_4;
    }
    if (ch === _Char___init__impl__6a9atx(45) && hasExponent) {
      if (current === start) {
        this.rw("Unexpected symbol '-' in numeric literal");
      }
      isExponentPositive = false;
      current = current + 1 | 0;
      continue $l$loop_4;
    }
    if (ch === _Char___init__impl__6a9atx(43) && hasExponent) {
      if (current === start) {
        this.rw("Unexpected symbol '+' in numeric literal");
      }
      isExponentPositive = true;
      current = current + 1 | 0;
      continue $l$loop_4;
    }
    if (ch === _Char___init__impl__6a9atx(45)) {
      if (!(current === start)) {
        this.rw("Unexpected symbol '-' in numeric literal");
      }
      isNegative = true;
      current = current + 1 | 0;
      continue $l$loop_4;
    }
    var token = charToTokenClass(ch);
    if (!(token === 0))
      break $l$loop_4;
    current = current + 1 | 0;
    var digit = Char__minus_impl_a2frrh(ch, _Char___init__impl__6a9atx(48));
    if (!(0 <= digit ? digit <= 9 : false)) {
      this.rw("Unexpected symbol '" + toString_1(ch) + "' in numeric literal");
    }
    if (hasExponent) {
      // Inline function 'kotlin.Long.times' call
      // Inline function 'kotlin.Long.plus' call
      exponentAccumulator = exponentAccumulator.k2(toLong(10)).i2(toLong(digit));
      continue $l$loop_4;
    }
    // Inline function 'kotlin.Long.times' call
    // Inline function 'kotlin.Long.minus' call
    accumulator = accumulator.k2(toLong(10)).j2(toLong(digit));
    if (accumulator.v(new Long(0, 0)) > 0) {
      this.rw('Numeric value overflow');
    }
  }
  var hasChars = !(current === start);
  if (start === current || (isNegative && start === (current - 1 | 0))) {
    this.rw('Expected numeric literal');
  }
  if (hasQuotation) {
    if (!hasChars) {
      this.rw('EOF');
    }
    if (!(charSequenceGet(this.y11(), current) === _Char___init__impl__6a9atx(34))) {
      this.rw('Expected closing quotation mark');
    }
    current = current + 1 | 0;
  }
  this.mu_1 = current;
  if (hasExponent) {
    var doubleAccumulator = accumulator.x2() * consumeNumericLiteral$calculateExponent(exponentAccumulator, isExponentPositive);
    if (doubleAccumulator > (new Long(-1, 2147483647)).x2() || doubleAccumulator < (new Long(0, -2147483648)).x2()) {
      this.rw('Numeric value overflow');
    }
    // Inline function 'kotlin.math.floor' call
    if (!(Math.floor(doubleAccumulator) === doubleAccumulator)) {
      this.rw("Can't convert " + doubleAccumulator + ' to Long');
    }
    accumulator = numberToLong(doubleAccumulator);
  }
  var tmp_0;
  if (isNegative) {
    tmp_0 = accumulator;
  } else if (!accumulator.equals(new Long(0, -2147483648))) {
    tmp_0 = accumulator.n2();
  } else {
    this.rw('Numeric value overflow');
  }
  return tmp_0;
};
protoOf(AbstractJsonLexer).mz = function () {
  var current = this.b12();
  if (current === charSequenceLength(this.y11())) {
    this.rw('EOF');
  }
  var tmp;
  if (charSequenceGet(this.y11(), current) === _Char___init__impl__6a9atx(34)) {
    current = current + 1 | 0;
    tmp = true;
  } else {
    tmp = false;
  }
  var hasQuotation = tmp;
  var result = consumeBoolean2(this, current);
  if (hasQuotation) {
    if (this.mu_1 === charSequenceLength(this.y11())) {
      this.rw('EOF');
    }
    if (!(charSequenceGet(this.y11(), this.mu_1) === _Char___init__impl__6a9atx(34))) {
      this.rw('Expected closing quotation mark');
    }
    this.mu_1 = this.mu_1 + 1 | 0;
  }
  return result;
};
function charToTokenClass(c) {
  var tmp;
  // Inline function 'kotlin.code' call
  if (Char__toInt_impl_vasixd(c) < 126) {
    var tmp_0 = CharMappings_getInstance().j12_1;
    // Inline function 'kotlin.code' call
    tmp = tmp_0[Char__toInt_impl_vasixd(c)];
  } else {
    tmp = 0;
  }
  return tmp;
}
function tokenDescription(token) {
  return token === 1 ? "quotation mark '\"'" : token === 2 ? "string escape sequence '\\'" : token === 4 ? "comma ','" : token === 5 ? "colon ':'" : token === 6 ? "start of the object '{'" : token === 7 ? "end of the object '}'" : token === 8 ? "start of the array '['" : token === 9 ? "end of the array ']'" : token === 10 ? 'end of the input' : token === 127 ? 'invalid token' : 'valid token';
}
function escapeToChar(c) {
  return c < 117 ? CharMappings_getInstance().i12_1[c] : _Char___init__impl__6a9atx(0);
}
function initEscape($this) {
  var inductionVariable = 0;
  if (inductionVariable <= 31)
    do {
      var i = inductionVariable;
      inductionVariable = inductionVariable + 1 | 0;
      initC2ESC($this, i, _Char___init__impl__6a9atx(117));
    }
     while (inductionVariable <= 31);
  initC2ESC($this, 8, _Char___init__impl__6a9atx(98));
  initC2ESC($this, 9, _Char___init__impl__6a9atx(116));
  initC2ESC($this, 10, _Char___init__impl__6a9atx(110));
  initC2ESC($this, 12, _Char___init__impl__6a9atx(102));
  initC2ESC($this, 13, _Char___init__impl__6a9atx(114));
  initC2ESC_0($this, _Char___init__impl__6a9atx(47), _Char___init__impl__6a9atx(47));
  initC2ESC_0($this, _Char___init__impl__6a9atx(34), _Char___init__impl__6a9atx(34));
  initC2ESC_0($this, _Char___init__impl__6a9atx(92), _Char___init__impl__6a9atx(92));
}
function initCharToToken($this) {
  var inductionVariable = 0;
  if (inductionVariable <= 32)
    do {
      var i = inductionVariable;
      inductionVariable = inductionVariable + 1 | 0;
      initC2TC($this, i, 127);
    }
     while (inductionVariable <= 32);
  initC2TC($this, 9, 3);
  initC2TC($this, 10, 3);
  initC2TC($this, 13, 3);
  initC2TC($this, 32, 3);
  initC2TC_0($this, _Char___init__impl__6a9atx(44), 4);
  initC2TC_0($this, _Char___init__impl__6a9atx(58), 5);
  initC2TC_0($this, _Char___init__impl__6a9atx(123), 6);
  initC2TC_0($this, _Char___init__impl__6a9atx(125), 7);
  initC2TC_0($this, _Char___init__impl__6a9atx(91), 8);
  initC2TC_0($this, _Char___init__impl__6a9atx(93), 9);
  initC2TC_0($this, _Char___init__impl__6a9atx(34), 1);
  initC2TC_0($this, _Char___init__impl__6a9atx(92), 2);
}
function initC2ESC($this, c, esc) {
  if (!(esc === _Char___init__impl__6a9atx(117))) {
    // Inline function 'kotlin.code' call
    var tmp$ret$0 = Char__toInt_impl_vasixd(esc);
    $this.i12_1[tmp$ret$0] = numberToChar(c);
  }
}
function initC2ESC_0($this, c, esc) {
  // Inline function 'kotlin.code' call
  var tmp$ret$0 = Char__toInt_impl_vasixd(c);
  return initC2ESC($this, tmp$ret$0, esc);
}
function initC2TC($this, c, cl) {
  $this.j12_1[c] = cl;
}
function initC2TC_0($this, c, cl) {
  // Inline function 'kotlin.code' call
  var tmp$ret$0 = Char__toInt_impl_vasixd(c);
  return initC2TC($this, tmp$ret$0, cl);
}
function CharMappings() {
  CharMappings_instance = this;
  this.i12_1 = charArray(117);
  this.j12_1 = new Int8Array(126);
  initEscape(this);
  initCharToToken(this);
}
var CharMappings_instance;
function CharMappings_getInstance() {
  if (CharMappings_instance == null)
    new CharMappings();
  return CharMappings_instance;
}
function StringJsonLexerWithComments(source) {
  StringJsonLexer.call(this, source);
}
protoOf(StringJsonLexerWithComments).px = function () {
  var source = this.y11();
  var cpos = this.b12();
  if (cpos >= source.length || cpos === -1)
    return 10;
  this.mu_1 = cpos + 1 | 0;
  return charToTokenClass(charSequenceGet(source, cpos));
};
protoOf(StringJsonLexerWithComments).lx = function () {
  var current = this.b12();
  if (current >= this.y11().length || current === -1)
    return false;
  return this.c12(charSequenceGet(this.y11(), current));
};
protoOf(StringJsonLexerWithComments).yy = function (expected) {
  var source = this.y11();
  var current = this.b12();
  if (current >= source.length || current === -1) {
    this.mu_1 = -1;
    this.e12(expected);
  }
  var c = charSequenceGet(source, current);
  this.mu_1 = current + 1 | 0;
  if (c === expected)
    return Unit_instance;
  else {
    this.e12(expected);
  }
};
protoOf(StringJsonLexerWithComments).kx = function () {
  var source = this.y11();
  var cpos = this.b12();
  if (cpos >= source.length || cpos === -1)
    return 10;
  this.mu_1 = cpos;
  return charToTokenClass(charSequenceGet(source, cpos));
};
protoOf(StringJsonLexerWithComments).b12 = function () {
  var current = this.mu_1;
  if (current === -1)
    return current;
  var source = this.y11();
  $l$loop_1: while (current < source.length) {
    var c = charSequenceGet(source, current);
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonLexer.isWs' call
    if (c === _Char___init__impl__6a9atx(32) || c === _Char___init__impl__6a9atx(10) || c === _Char___init__impl__6a9atx(13) || c === _Char___init__impl__6a9atx(9)) {
      current = current + 1 | 0;
      continue $l$loop_1;
    }
    if (c === _Char___init__impl__6a9atx(47) && (current + 1 | 0) < source.length) {
      var tmp0_subject = charSequenceGet(source, current + 1 | 0);
      if (tmp0_subject === _Char___init__impl__6a9atx(47)) {
        current = indexOf_0(source, _Char___init__impl__6a9atx(10), current + 2 | 0);
        if (current === -1) {
          current = source.length;
        } else {
          current = current + 1 | 0;
        }
        continue $l$loop_1;
      } else if (tmp0_subject === _Char___init__impl__6a9atx(42)) {
        current = indexOf(source, '*/', current + 2 | 0);
        if (current === -1) {
          this.mu_1 = source.length;
          this.rw('Expected end of the block comment: "*/", but had EOF instead');
        } else {
          current = current + 2 | 0;
        }
        continue $l$loop_1;
      }
    }
    break $l$loop_1;
  }
  this.mu_1 = current;
  return current;
};
function StringJsonLexer(source) {
  AbstractJsonLexer.call(this);
  this.t12_1 = source;
}
protoOf(StringJsonLexer).y11 = function () {
  return this.t12_1;
};
protoOf(StringJsonLexer).z11 = function (position) {
  return position < this.y11().length ? position : -1;
};
protoOf(StringJsonLexer).px = function () {
  var source = this.y11();
  var cpos = this.mu_1;
  $l$loop: while (!(cpos === -1) && cpos < source.length) {
    var _unary__edvuaz = cpos;
    cpos = _unary__edvuaz + 1 | 0;
    var c = charSequenceGet(source, _unary__edvuaz);
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonLexer.isWs' call
    if (c === _Char___init__impl__6a9atx(32) || c === _Char___init__impl__6a9atx(10) || c === _Char___init__impl__6a9atx(13) || c === _Char___init__impl__6a9atx(9))
      continue $l$loop;
    this.mu_1 = cpos;
    return charToTokenClass(c);
  }
  this.mu_1 = source.length;
  return 10;
};
protoOf(StringJsonLexer).lx = function () {
  var current = this.mu_1;
  if (current === -1)
    return false;
  var source = this.y11();
  $l$loop: while (current < source.length) {
    var c = charSequenceGet(source, current);
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonLexer.isWs' call
    if (c === _Char___init__impl__6a9atx(32) || c === _Char___init__impl__6a9atx(10) || c === _Char___init__impl__6a9atx(13) || c === _Char___init__impl__6a9atx(9)) {
      current = current + 1 | 0;
      continue $l$loop;
    }
    this.mu_1 = current;
    return this.c12(c);
  }
  this.mu_1 = current;
  return false;
};
protoOf(StringJsonLexer).b12 = function () {
  var current = this.mu_1;
  if (current === -1)
    return current;
  var source = this.y11();
  $l$loop: while (current < source.length) {
    var c = charSequenceGet(source, current);
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonLexer.isWs' call
    if (c === _Char___init__impl__6a9atx(32) || c === _Char___init__impl__6a9atx(10) || c === _Char___init__impl__6a9atx(13) || c === _Char___init__impl__6a9atx(9)) {
      current = current + 1 | 0;
    } else {
      break $l$loop;
    }
  }
  this.mu_1 = current;
  return current;
};
protoOf(StringJsonLexer).yy = function (expected) {
  if (this.mu_1 === -1) {
    this.e12(expected);
  }
  var source = this.y11();
  var cpos = this.mu_1;
  $l$loop: while (cpos < source.length) {
    var _unary__edvuaz = cpos;
    cpos = _unary__edvuaz + 1 | 0;
    var c = charSequenceGet(source, _unary__edvuaz);
    // Inline function 'kotlinx.serialization.json.internal.AbstractJsonLexer.isWs' call
    if (c === _Char___init__impl__6a9atx(32) || c === _Char___init__impl__6a9atx(10) || c === _Char___init__impl__6a9atx(13) || c === _Char___init__impl__6a9atx(9))
      continue $l$loop;
    this.mu_1 = cpos;
    if (c === expected)
      return Unit_instance;
    this.e12(expected);
  }
  this.mu_1 = -1;
  this.e12(expected);
};
protoOf(StringJsonLexer).ez = function () {
  this.yy(_Char___init__impl__6a9atx(34));
  var current = this.mu_1;
  var closingQuote = indexOf_0(this.y11(), _Char___init__impl__6a9atx(34), current);
  if (closingQuote === -1) {
    this.nx();
    this.f12(1, false);
  }
  var inductionVariable = current;
  if (inductionVariable < closingQuote)
    do {
      var i = inductionVariable;
      inductionVariable = inductionVariable + 1 | 0;
      if (charSequenceGet(this.y11(), i) === _Char___init__impl__6a9atx(92)) {
        return this.consumeString2(this.y11(), this.mu_1, i);
      }
    }
     while (inductionVariable < closingQuote);
  this.mu_1 = closingQuote + 1 | 0;
  // Inline function 'kotlin.text.substring' call
  // Inline function 'kotlin.js.asDynamic' call
  return this.y11().substring(current, closingQuote);
};
protoOf(StringJsonLexer).gz = function (keyToMatch, isLenient) {
  var positionSnapshot = this.mu_1;
  try {
    if (!(this.px() === 6))
      return null;
    var firstKey = this.bz(isLenient);
    if (!(firstKey === keyToMatch))
      return null;
    this.g12();
    if (!(this.px() === 5))
      return null;
    return this.bz(isLenient);
  }finally {
    this.mu_1 = positionSnapshot;
    this.g12();
  }
};
function StringJsonLexer_0(json, source) {
  return !json.zt_1.gv_1 ? new StringJsonLexer(source) : new StringJsonLexerWithComments(source);
}
function get_schemaCache(_this__u8e3s4) {
  return _this__u8e3s4.bu_1;
}
function createMapForCache(initialCapacity) {
  return HashMap_init_$Create$(initialCapacity);
}
//region block: post-declaration
protoOf(defer$1).ai = get_isNullable;
protoOf(defer$1).bi = get_isInline;
protoOf(defer$1).di = get_annotations;
//endregion
//region block: init
Companion_instance = new Companion();
Companion_instance_0 = new Companion_0();
Companion_instance_1 = new Companion_1();
Companion_instance_2 = new Companion_2();
Tombstone_instance = new Tombstone();
//endregion
//region block: exports
export {
  Default_getInstance as Default_getInstance3bgzrb1w1dmdh,
  JsonArray as JsonArray2urf8ey7u44sd,
  JsonObjectBuilder as JsonObjectBuilder2nl6rv6vdayuk,
  JsonObject as JsonObjectee06ihoeeiqj,
  JsonPrimitive_0 as JsonPrimitive1xkjzc5d7ihuv,
  JsonPrimitive as JsonPrimitive3ttzjh2ft5dnx,
  add as add2mhilexupr285,
  get_booleanOrNull as get_booleanOrNull376axlcpdhkmo,
  get_doubleOrNull as get_doubleOrNull2fo14gjg922um,
  get_intOrNull as get_intOrNulld29i64b3udf,
  get_jsonObject as get_jsonObject2u4z2ch1uuca9,
  putJsonArray as putJsonArray1vg6msz2wcer6,
  put_0 as puthzp5cbwyvxpw,
  put as put2xyujhcf0ewjd,
  put_1 as put3nck2c3wvxqib,
};
//endregion

//# sourceMappingURL=kotlinx-serialization-kotlinx-serialization-json.mjs.map
