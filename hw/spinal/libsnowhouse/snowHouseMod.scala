package libsnowhouse

import scala.collection.immutable
import scala.collection.mutable._
import spinal.core._
import spinal.core.formal._
import spinal.lib._
import spinal.lib.misc.pipeline._
import spinal.lib.bus.tilelink

import libcheesevoyage.general._
import libcheesevoyage.math._
import libcheesevoyage.bus.lcvStall._
import libcheesevoyage.bus.lcvBus._

import java.io._

//sealed trait SnowHouseInstrSourceKind
//case class SnowHouseInstrRamIo(
//  cfg: SnowHouseConfig
//) extends Component {
//}
case class SnowHouseInstrDataDualRamIo(
  cfg: SnowHouseConfig,
) extends Bundle {
  val ibus = (
    !cfg.useLcvInstrBus
  ) generate (
    new LcvStallIo[BusHostPayload, BusDevPayload](
      sendPayloadType=Some(BusHostPayload(cfg=cfg, isIbus=true)),
      recvPayloadType=Some(BusDevPayload(cfg=cfg, isIbus=true)),
    )
  )
  val lcvIbus = (
    cfg.useLcvInstrBus
  ) generate (
    slave(LcvBusIo(
      cfg=cfg.subCfg.lcvIbusEtcCfg.loBusCfg,
    ))
  )
  val dbus = (
    !cfg.useLcvDataBus
  ) generate (
    new LcvStallIo[BusHostPayload, BusDevPayload](
      sendPayloadType=Some(BusHostPayload(cfg=cfg, isIbus=false)),
      recvPayloadType=Some(BusDevPayload(cfg=cfg, isIbus=false)),
    )
  )
  val lcvDbus = (
    cfg.useLcvDataBus
  ) generate (
    slave(LcvBusIo(
      cfg=cfg.subCfg.lcvDbusEtcCfg.loBusCfg,
    ))
  )
  //val dcacheHaveHazard = Bool()
  val dbusExtraReady = (
    !cfg.useLcvDataBus
  ) generate (
    Vec.fill(cfg.lowerMyFanoutMain)(
      Bool()
    )
  )
  val dbusLdReady = (
    !cfg.useLcvDataBus
  ) generate (
    Bool()
  )
  if (!cfg.useLcvInstrBus) {
    slave(ibus)
  } else {
  }
  if (!cfg.useLcvDataBus) {
    slave(dbus)
    out(dbusExtraReady)
    out(dbusLdReady)
  } else {
  }
  //in(dcacheHaveHazard)
}
//case class SnowHouseDirectMappedIcacheIo(
//  cfg: SnowHouseConfig
//) extends Bundle {
//}
//case class SnowHouseDirectMappedIcache(
//  cfg: SnowHouseConfig
//) extends Component {
//}
case class SnowHouseInstrDataDualRam(
  cfg: SnowHouseConfig,
  //isInstr: Boolean,
  instrInitBigInt: Seq[BigInt],
  dataInitBigInt: Seq[BigInt],
) extends Component {
  //val io = slave(new LcvStallIo[HostPayloadT, DevPayloadT](
  //  sendPayloadType=Some(sendPayloadType()),
  //  recvPayloadType=Some(recvPayloadType()),
  //))
  val io = SnowHouseInstrDataDualRamIo(cfg=cfg)
  //--------
  val instrRamKind = (
    ////false
    ////true
    ////0
    ////5
    ////2
    //1
    cfg.instrRamKind
  )
  // BEGIN: old, non-icache code
  val myNonIcacheArea = (
    //noIcache
    instrRamKind > 0
    && !cfg.useLcvInstrBus
  ) generate (new Area {
    val instrRamDepth = instrInitBigInt.size
    val instrRam = FpgacpuRamSimpleDualPort(
      cfg=FpgacpuRamSimpleDualPortConfig(
        wordType=UInt(cfg.instrMainWidth bits),
        depth=instrRamDepth,
        initBigInt=Some(instrInitBigInt),
      )
    )
    //--------
    val fastIbusReady = false
    val rReadyPipe1 = Reg(Bool(), init=False)
    val rInstrPipe1 = Reg(UInt(cfg.instrMainWidth bits)) init(0x0)

    val rIbusReadyCnt = Reg(UInt(8 bits)) init(0)
    val rIbusReadyState = Reg(Bool(), init=False)

    val nextReady = Bool()
    if (fastIbusReady) {
      nextReady := RegNext(nextReady, init=nextReady.getZero)
    } else {
      if (!cfg.useLcvInstrBus) {
        io.ibus.ready.setAsReg() init(False)
      } else {
        io.lcvIbus.h2dBus.ready.setAsReg() init(False)
        io.lcvIbus.d2hBus.valid.setAsReg() init(False)
      }
    }

    if (fastIbusReady) {
      io.ibus.ready := io.ibus.rValid
    } else {
      if (!cfg.useLcvInstrBus) {
        io.ibus.ready := nextReady
      } else {
        io.lcvIbus.h2dBus.ready := nextReady
        io.lcvIbus.d2hBus.valid := nextReady
      }
      nextReady := False
      when (
        if (!cfg.useLcvInstrBus) (
          io.ibus.nextValid
        ) else (
          io.lcvIbus.h2dBus.valid
        )
      ) {
        when (rIbusReadyCnt > 0) {
          rIbusReadyCnt := rIbusReadyCnt - 1
        } otherwise {
          rIbusReadyState := !rIbusReadyState
          when (!rIbusReadyState) {
            rIbusReadyCnt := (
              //5
              instrRamKind
            )
          } otherwise {
            rIbusReadyCnt := 0
          }
        }
        when ((rIbusReadyCnt - 1).msb) {
          nextReady := True
        }
      }
    }
    instrRam.io.rdEn := (
      (
        if (!cfg.useLcvInstrBus) (
          io.ibus.rValid
        ) else (
          RegNext(io.lcvIbus.h2dBus.valid, init=False)
        )
      )
      && nextReady
    )
    instrRam.io.rdAddr := (
      if (!cfg.useLcvInstrBus) (
        (io.ibus.sendData.addr >> 2)
        .resized
      ) else (
        (io.lcvIbus.h2dBus.addr >> 2)
        .resized
      )
    )
    val tempInstr = UInt(instrRam.io.rdData.getWidth bits)
    tempInstr := RegNext(tempInstr, init=tempInstr.getZero)
    when (
      RegNext(
        next=(
          if (!cfg.useLcvInstrBus) (
            io.ibus.rValid
          ) else (
            RegNext(io.lcvIbus.h2dBus.valid, init=False)
          )
        ),
        init=False,
      ) && RegNext(
        next=nextReady,
        init=False,
      )
    ) {
      tempInstr := RegNext(instrRam.io.rdData.asUInt)
    }
    //val myLcvIbusSrcFifo = (
    //  cfg.useLcvInstrBus
    //) generate (
    //  StreamFifo(
    //    dataType=cloneOf(io.lcvIbus.h2dBus.src),
    //    depth=2,
    //    latency=0,
    //    forFMax=true,
    //  )
    //)
    if (!cfg.useLcvInstrBus) {
      io.ibus.recvData.instr := tempInstr
    } else {
      io.lcvIbus.d2hBus.data := tempInstr
      //io.lcvIbus.d2hBus.payload := io.lcvIbus.d2hBus.payload.getZero
      //io.lcvIbus.d2hBus.src.allowOverride

      ////myLcvIbusSrcFifo.io.push.valid := io.lcvIbus.h2dBus.fire
      ////myLcvIbusSrcFifo.io.push.payload := io.lcvIbus.h2dBus.src
      ////myLcvIbusSrcFifo.io.pop.ready := io.lcvIbus.d2hBus.fire

      ////val myHistH2dSrc = (
      ////  History[UInt](
      ////    that=io.lcvIbus.h2dBus.src,
      ////    length=3,
      ////    when=(
      ////      io.lcvIbus.h2dBus.fire
      ////    ),
      ////    init=io.lcvIbus.h2dBus.src.getZero,
      ////  )
      ////)
      def myPopStm = (
        io.lcvIbus.h2dBus
      )
      def myPopStmPayloadSrc = (
        io.lcvIbus.h2dBus.src
      )

      io.lcvIbus.d2hBus.src := (
        //RegNext(io.lcvIbus.h2dBus.src, init=io.lcvIbus.h2dBus.src.getZero)
        //myLcvIbusSrcFifo.io.pop.payload
        //RegNextWhen(
          RegNextWhen(
            RegNextWhen(
              next=myPopStmPayloadSrc,
              cond=myPopStm.fire,
              init=myPopStmPayloadSrc.getZero,
            ),
            cond=myPopStm.fire,
            init=myPopStmPayloadSrc.getZero,
          ),
        //  cond=myD2hPopStm.fire,
        //  init=myD2hPopPayloadSrc.getZero
        //)
      )
      //io.lcvIbus.d2hBus.data.allowOverride
      //io.lcvIbus.d2hBus.data := tempInstr
    }
    instrRam.io.wrEn := False
    instrRam.io.wrAddr := instrRam.io.wrAddr.getZero
    instrRam.io.wrData := instrRam.io.wrData.getZero
  })
  // END: old, non-icache code
  //--------
  val instrRamArea = (
    //!noIcache
    instrRamKind == 0
    && !cfg.useLcvInstrBus
  ) generate (new Area {
    setName("SnowHouseInstrDataDualRam_instrRamArea")
    val depth = instrInitBigInt.size
    val icache = SnowHouseCache(
      cfg=cfg,
      isIcache=true,
      //forFmax=(
      //  false
      //  //true
      //),
    )
    //icache.io.haveHazard := io.icacheHaveHazard
    val m2sTransfers = tilelink.M2sTransfers(
      get=tilelink.SizeRange(
        cfg.mainWidth / 8,
        //cfg.mainWidth / 8,
        icache.cacheCfg.lineSizeBytes
      ),
      putFull=tilelink.SizeRange(
        cfg.mainWidth / 8,
        //cfg.mainWidth / 8
        icache.cacheCfg.lineSizeBytes
      ),
    )
    val addrMapping = spinal.lib.bus.misc.SizeMapping(
      base=0x0,
      size=(
        //1
        //cfg.mainWidth / 8
        //depth
        //2
        cfg.subCfg.totalNumBusHosts
        //icache.bridgeCfg.tlCfg.sizeBytes
      ),
    )
    val m2sSource = tilelink.M2sSource(
      id=addrMapping,
      emits=m2sTransfers,
    )
    val m2sAgent = tilelink.M2sAgent(
      name=this,
      mapping=m2sSource
    )
    val m2sCfg = tilelink.M2sParameters(
      addressWidth=(
        //cfg.mainWidth
        log2Up(depth * (cfg.mainWidth / 8))
      ),
      dataWidth=cfg.instrMainWidth,
      masters=Array[tilelink.M2sAgent](m2sAgent),
    )
    val myRam = new tilelink.Ram(
      p=m2sCfg.toNodeParameters(),
      bytes=(
        depth * (cfg.instrMainWidth / 8)
      ),
    )
    myRam.mem.initBigInt(instrInitBigInt, allowNegative=true)

    icache.io.bus.nextValid := (
      io.ibus.nextValid
    )
    icache.io.bus.sendData := (
      io.ibus.sendData
    )
    io.ibus.recvData := (
      icache.io.bus.recvData
    )
    io.ibus.ready := (
      icache.io.bus.ready
    )
    //io.ibusExtraReady.addAttribute(KeepAttribute.keep)
    //io.ibusExtraReady := icache.io.busExtraReady

    //myRam.io.up << icache.io.tlBus
    //myRam.io.up.a << icache.io.tlBus.a
    myRam.io.up.a.opcode := icache.io.tlBus.a.opcode
    myRam.io.up.a.param := icache.io.tlBus.a.param
    myRam.io.up.a.source := icache.io.tlBus.a.source
    myRam.io.up.a.address := icache.io.tlBus.a.address.resize(
      myRam.io.up.a.address.getWidth
    )
    myRam.io.up.a.size := icache.io.tlBus.a.size
    myRam.io.up.a.mask := icache.io.tlBus.a.mask
    myRam.io.up.a.data := icache.io.tlBus.a.data
    myRam.io.up.a.corrupt := icache.io.tlBus.a.corrupt
    myRam.io.up.a.debugId := icache.io.tlBus.a.debugId

    myRam.io.up.a.valid := icache.io.tlBus.a.valid
    icache.io.tlBus.a.ready := myRam.io.up.a.ready

    //myRam.io.up.a.address.allowOverride
    //myRam.io.up.a.address := (
    //  icache.io.tlBus.a.address.resized
    //)
    icache.io.tlBus.d << myRam.io.up.d
    //myRam.io.up.a <-/< icache.io.tlBus.a
    //icache.io.tlBus.d <-/< myRam.io.up.d
  })
  //--------
  val myLcvNonIcacheArea = (
    instrRamKind > 0
    && cfg.useLcvInstrBus
  ) generate (new Area {
    val depth = instrInitBigInt.size

    val myMaxIshInstrRamKind = 5//6//5
    val haveFastLcvBusMem = (
      instrRamKind < myMaxIshInstrRamKind
    )

    val myMemCfg = LcvBusMemConfig(
      busCfg=(
        if (!haveFastLcvBusMem) (
          //cfg.subCfg.lcvIbusEtcCfg.loBusCfg
          LcvBusConfig(
            mainCfg=(
              cfg.subCfg.lcvIbusEtcCfg.mainCfg
              .mkCopyWithAllowingBurst(burstKind=LcvBusBurstKind.Linear)
              .mkCopyWithoutByteEn(None)
            ),
            cacheCfg=Some(cfg.subCfg.lcvIbusEtcCfg.loBusCacheCfg),
          )
        ) else (
          cfg.subCfg.lcvIbusEtcCfg.loBusCfg
        )
      ),
      depth=depth,
      initBigInt=Some(instrInitBigInt),
      arrRamStyleAltera="no_rw_check, M10K",
      arrRamStyleXilinx="block",
    )
    val memSlowUnlessBurst = (
      //instrRamKind >= myMaxIshInstrRamKind
      !haveFastLcvBusMem
    ) generate (
      LcvBusMemSlowUnlessBurst(cfg=myMemCfg)
    )
    //val myDeburster = (
    //  !haveFastLcvBusMem
    //) generate (
    //  LcvBusDeburster(cfg=LcvBusDebursterConfig(
    //    loBusCfg=myMemCfg.busCfg
    //  ))
    //)

    //val myH2dShiftedDataStmAdapter = (
    //  //!cfg.busCfg.haveByteEn
    //  !haveFastLcvBusMem
    //) generate (
    //  LcvBusH2dShiftedDataEtcStreamAdapter(
    //    cfg=LcvBusH2dShiftedDataEtcStreamAdapterConfig(
    //      loBusCfg=myMemCfg.busCfg
    //    )
    //  )
    //)
    //val myD2hShiftedDataStmAdapter = (
    //  //!cfg.busCfg.haveByteEn
    //  !haveFastLcvBusMem
    //) generate (
    //  LcvBusD2hShiftedDataEtcStreamAdapter(
    //    cfg=LcvBusD2hShiftedDataEtcStreamAdapterConfig(
    //      busCfg=myMemCfg.busCfg
    //    )
    //  )
    //)
    val memFastWhenBurst = (
      ////instrRamKind < myMaxIshInstrRamKind
      haveFastLcvBusMem
    ) generate (
      LcvBusMem(cfg=myMemCfg)
    )
    val myMemIo = (
      if (
        //instrRamKind >= myMaxIshInstrRamKind
        !haveFastLcvBusMem
      ) (
        //memSlowUnlessBurst.io
        cloneOf(memSlowUnlessBurst.io)
      ) else (
        memFastWhenBurst.io
      )
    )

    if (!haveFastLcvBusMem) {
      //memSlowUnlessBurst.io.bus.h2dBus << myMemIo.bus.h2dBus
      ////.throwWhen(
      ////  History(
      ////    that=False,
      ////    length=2,
      ////    when=myMemIo.bus.h2dBus.fire,
      ////    init=True,
      ////  ).last
      ////)
      ////myMemIo.bus.h2dBus.translateInto(memSlowUnlessBurst.io.bus.h2dBus)(
      ////  dataAssignment=(outp, inp) => {
      ////    outp := inp
      ////    outp.addr.allowOverride
      ////    outp.addr := RegNextWhen(
      ////      memSlowUnlessBurst.io.bus.h2dBus.addr,
      ////      cond=memSlowUnlessBurst.io.bus.h2dBus.fire,
      ////      init=memSlowUnlessBurst.io.bus.h2dBus.addr.getZero,
      ////    )
      ////  }
      ////)
      ////myMemIo.bus.d2hBus << memSlowUnlessBurst.io.bus.d2hBus.throwWhen(
      ////  History(
      ////    that=False,
      ////    length=2,
      ////    when=memSlowUnlessBurst.io.bus.d2hBus.fire,
      ////    init=True,
      ////  ).last
      ////)
      ////myMemIo.bus.h2dBus.translateInto(memSlowUnlessBurst.io.bus.h2dBus)(
      ////  dataAssignment=(outp, inp) => {
      ////    //outp := inp
      ////    //outp.addr.allowOverride
      ////    outp/*.addr*/ := RegNextWhen(
      ////      inp,
      ////      cond=memSlowUnlessBurst.io.bus.h2dBus.fire,
      ////      init=inp.getZero,
      ////    )
      ////  }
      ////)
      //myMemIo.bus.d2hBus << memSlowUnlessBurst.io.bus.d2hBus
      //memSlowUnlessBurst.io.bus.h2dBus << myMemIo.bus.h2dBus
      //.throwWhen(
      //  History(
      //    that=False,
      //    length=2,
      //    when=myMemIo.bus.h2dBus.fire,
      //    init=True,
      //  ).last
      //)
      myMemIo.bus.h2dBus.translateInto(memSlowUnlessBurst.io.bus.h2dBus)(
        dataAssignment=(outp, inp) => {
          //outp := inp
          //outp.addr.allowOverride
          outp/*.addr*/ := RegNextWhen(
            inp,
            cond=memSlowUnlessBurst.io.bus.h2dBus.fire,
            init=inp.getZero,
          )
        }
      )
      myMemIo.bus.d2hBus << memSlowUnlessBurst.io.bus.d2hBus
      //.throwWhen(
      //  History(
      //    that=False,
      //    length=2,
      //    when=memSlowUnlessBurst.io.bus.d2hBus.fire,
      //    init=True,
      //  ).last
      //)
    }

    io.lcvIbus.h2dBus.translateInto(
      myMemIo.bus.h2dBus
    )(
      dataAssignment=(outp, inp) => {
        outp.mainNonBurstInfo.infoShared := (
          inp.mainNonBurstInfo.infoShared
        )
        outp.mainNonBurstInfo.infoByteSizeEtc := (
          inp.mainNonBurstInfo.infoByteSizeEtc
        )
        if (outp.mainBurstInfo != null) {
          outp.mainBurstInfo := outp.mainBurstInfo.getZero
        }
      }
    )
    myMemIo.bus.d2hBus.translateInto(
      io.lcvIbus.d2hBus
    )(
      dataAssignment=(outp, inp) => {
        outp.mainNonBurstInfo := inp.mainNonBurstInfo
      }
    )
    //myMemIo.bus.h2dBus.valid := io.lcvIbus.h2dBus.valid
    //myMemIo.bus.h2dBus.mainNonBurstInfo := (
    //  io.lcvIbus.h2dBus.mainNonBurstInfo
    //)
    //myMemIo.bus.h2dBus.mainBurstInfo.burstCnt := 0x0
    //myMemIo.bus.h2dBus.mainBurstInfo.burstFirst := False
    //myMemIo.bus.h2dBus.mainBurstInfo.burstLast := False
    //io.lcvIbus.h2dBus.ready := myMemIo.bus.h2dBus.ready

    //io.lcvIbus.d2hBus.valid := myMemIo.bus.d2hBus.valid
    //io.lcvIbus.d2hBus.mainNonBurstInfo := (
    //  myMemIo.bus.d2hBus.mainNonBurstInfo
    //)
    //myMemIo.bus.d2hBus.ready := io.lcvIbus.d2hBus.ready
  })
  val lcvInstrRamArea = (
    instrRamKind == 0
    && cfg.useLcvInstrBus
  ) generate (new Area {
    val depth = instrInitBigInt.size
    val icache = LcvBusCache(
      cfg=cfg.subCfg.lcvIbusEtcCfg
    )
    val haveFastLcvBusMem = (
      true
      //false
    )
    val myMemCfg = LcvBusMemConfig(
      busCfg=cfg.subCfg.lcvIbusEtcCfg.hiBusCfg,
      depth=depth,
      initBigInt=Some(instrInitBigInt),
      arrRamStyleAltera="no_rw_check, M10K",
      arrRamStyleXilinx="block",
    )
    val memSlowUnlessBurst = (
      !haveFastLcvBusMem
    ) generate (
      LcvBusMemSlowUnlessBurst(cfg=myMemCfg)
    )
    val memFastWhenBurst = (
      haveFastLcvBusMem
    ) generate (
      LcvBusMem(cfg=myMemCfg)
    )
    val myMemIo = (
      if (!haveFastLcvBusMem) (
        //memSlowUnlessBurst.io
        cloneOf(memSlowUnlessBurst.io)
      ) else (
        memFastWhenBurst.io
      )
    )
    if (!haveFastLcvBusMem) {
      //memSlowUnlessBurst.io.bus.h2dBus << myMemIo.bus.h2dBus
      //.throwWhen(
      //  History(
      //    that=False,
      //    length=2,
      //    when=myMemIo.bus.h2dBus.fire,
      //    init=True,
      //  ).last
      //)
      myMemIo.bus.h2dBus.translateInto(memSlowUnlessBurst.io.bus.h2dBus)(
        dataAssignment=(outp, inp) => {
          //outp := inp
          //outp.addr.allowOverride
          outp/*.addr*/ := RegNextWhen(
            inp,
            cond=memSlowUnlessBurst.io.bus.h2dBus.fire,
            init=inp.getZero,
          )
        }
      )
      myMemIo.bus.d2hBus << memSlowUnlessBurst.io.bus.d2hBus
      //.throwWhen(
      //  History(
      //    that=False,
      //    length=2,
      //    when=memSlowUnlessBurst.io.bus.d2hBus.fire,
      //    init=True,
      //  ).last
      //)
    }
    //io.lcvIbus <> icache.io.loBus
    //io.lcvIbus.h2dBus >/-> icache.io.loBus.h2dBus
    //io.lcvIbus.d2hBus <-/< icache.io.loBus.d2hBus
    icache.io.loBus << io.lcvIbus
    myMemIo.bus <> icache.io.hiBus
  })
  val lcvDataRamArea = (
    cfg.useLcvDataBus
  ) generate (new Area {
    val haveDcache = (
      true
      //false
    )
    val haveFastLcvBusMem = (
      true
      //false
    )
    val haveDebursterForSlowLcvBusMem = (
      //false
      true
    )
    val depth = dataInitBigInt.size
    val dcache = (
      haveDcache
    ) generate (
      LcvBusCache(cfg=cfg.subCfg.lcvDbusEtcCfg)
    )
    dcache.io.mmioHiBus.h2dBus.ready := False
    dcache.io.mmioHiBus.d2hBus.valid := False
    dcache.io.mmioHiBus.d2hBus.payload := (
      dcache.io.mmioHiBus.d2hBus.payload.getZero
    )
    val myMemCfg = LcvBusMemConfig(
      busCfg=(
        if (
          !haveDcache
        ) (
          if (!haveFastLcvBusMem) (
            LcvBusConfig(
              mainCfg=(
                cfg.subCfg.lcvDbusEtcCfg.hiBusCfg.mainCfg
                .mkCopyWithoutByteEn(None)
              ),
              cacheCfg=cfg.subCfg.lcvDbusEtcCfg.hiBusCfg.cacheCfg
            )
          ) else (
            cfg.subCfg.lcvDbusEtcCfg.loBusCfg
          )
        ) else (
          cfg.subCfg.lcvDbusEtcCfg.hiBusCfg
        )
      ),
      depth=depth,
      initBigInt=Some(dataInitBigInt),
      arrRamStyleAltera="no_rw_check, M10K",
      arrRamStyleXilinx="block",
    )
    val memSlowUnlessBurst = (
      !haveFastLcvBusMem
    ) generate (
      LcvBusMemSlowUnlessBurst(cfg=myMemCfg)
    )
    val memFastWhenBurst = (
      haveFastLcvBusMem
    ) generate (
      LcvBusMem(cfg=myMemCfg)
    )
    val myDeburster = (
      !haveFastLcvBusMem
      && haveDebursterForSlowLcvBusMem
    ) generate (
      LcvBusDeburster(cfg=LcvBusDebursterConfig(
        loBusCfg=myMemCfg.busCfg
      ))
    )
    val myLoBus = (
      if (!haveFastLcvBusMem) (
        if (!haveDebursterForSlowLcvBusMem) (
          memSlowUnlessBurst.io.bus
        ) else (
          myDeburster.io.loBus
        )
      ) else (
        memFastWhenBurst.io.bus
      )
    )
    if (!haveDcache) {
      io.lcvDbus.h2dBus.translateInto(myLoBus.h2dBus)(
        dataAssignment=(outp, inp) => {
          outp.mainNonBurstInfo := inp.mainNonBurstInfo
          //outp.mainNonBurstInfo.infoShared := (
          //  inp.mainNonBurstInfo.infoShared
          //)
          if (outp.mainBurstInfo != null) {
            outp.mainBurstInfo := outp.mainBurstInfo.getZero
          }
        }
      )
      //val myTempLoD2hBusStm = cloneOf(myLoBus.d2hBus)
      myLoBus.d2hBus.translateInto(io.lcvDbus.d2hBus)(
        dataAssignment=(outp, inp) => {
          outp.mainNonBurstInfo := inp.mainNonBurstInfo
        }
      )
    } else { // if (haveDcache)
      //io.lcvDbus <> dcache.io.loBus
      dcache.io.loBus.h2dBus << io.lcvDbus.h2dBus 
      //io.lcvDbus.d2hBus <-/< dcache.io.loBus.d2hBus
      io.lcvDbus.d2hBus << dcache.io.loBus.d2hBus

      myLoBus <> dcache.io.hiBus
    }
    if (
      !haveFastLcvBusMem
      && haveDebursterForSlowLcvBusMem
    ) {
      //myDeburster.io.hiBus <> memSlowUnlessBurst.io.bus
      myDeburster.io.hiBus.h2dBus.translateInto(
        memSlowUnlessBurst.io.bus.h2dBus
      )(
        dataAssignment=(outp, inp) => {
          outp.mainNonBurstInfo := inp.mainNonBurstInfo
          outp.mainBurstInfo := outp.mainBurstInfo.getZero
        }
      )
      memSlowUnlessBurst.io.bus.d2hBus.translateInto(
        myDeburster.io.hiBus.d2hBus
      )(
        dataAssignment=(outp, inp) => {
          outp.mainNonBurstInfo := inp.mainNonBurstInfo
        }
      )
    }
  })

  val dataRamArea = (
    !cfg.useLcvDataBus
  ) generate (new Area {
    setName("SnowHouseInstrDataDualRam_dataRamArea")
    val depth = dataInitBigInt.size
    val dcache = SnowHouseCache(
      cfg=cfg,
      isIcache=false,
      //forFmax=true,
    )
    //dcache.io.haveHazard := io.dcacheHaveHazard
    val m2sTransfers = tilelink.M2sTransfers(
      get=tilelink.SizeRange(
        cfg.mainWidth / 8,
        //cfg.mainWidth / 8,
        dcache.cacheCfg.lineSizeBytes
      ),
      putFull=tilelink.SizeRange(
        cfg.mainWidth / 8,
        //cfg.mainWidth / 8
        dcache.cacheCfg.lineSizeBytes
      ),
    )
    val addrMapping = spinal.lib.bus.misc.SizeMapping(
      base=0x0,
      size=(
        //1
        //cfg.mainWidth / 8
        //depth
        //2
        cfg.subCfg.totalNumBusHosts
        //dcache.bridgeCfg.tlCfg.sizeBytes
      ),
    )
    val m2sSource = tilelink.M2sSource(
      id=addrMapping,
      emits=m2sTransfers,
    )
    val m2sAgent = tilelink.M2sAgent(
      name=this,
      mapping=m2sSource
    )
    val m2sCfg = tilelink.M2sParameters(
      addressWidth=(
        //cfg.mainWidth
        log2Up(depth * (cfg.mainWidth / 8))
      ),
      dataWidth=cfg.mainWidth,
      masters=Array[tilelink.M2sAgent](m2sAgent),
    )
    val myRam = new tilelink.Ram(
      p=m2sCfg.toNodeParameters(),
      bytes=(
        depth * (cfg.mainWidth / 8)
      ),
    )
    myRam.mem.initBigInt(dataInitBigInt)
    myRam.mem.addAttribute("ram_style", "block")

    //val bridgeCfg = LcvStallToTilelinkConfig(
    //  addrWidth=(
    //    //cfg.mainWidth
    //    log2Up(depth * (cfg.mainWidth / 8))
    //  ),
    //  dataWidth=cfg.mainWidth,
    //  sizeBytes=cfg.mainWidth / 8,
    //  srcWidth=1,
    //  isDual=false,
    //)
    //val bridge = LcvStallToTilelink(
    //  cfg=bridgeCfg,
    //)
    //bridge.io.lcvStall.nextValid := io.dbus.nextValid
    //bridge.io.lcvStall.sendData.addr := io.dbus.sendData.addr.resized
    //bridge.io.lcvStall.sendData.data := io.dbus.sendData.data
    //bridge.io.lcvStall.sendData.src := 0x0
    //bridge.io.lcvStall.sendData.isWrite := (
    //  io.dbus.sendData.accKind.asBits(1)
    //)
    //io.dbus.ready := bridge.io.lcvStall.ready
    //io.dbus.recvData.data := bridge.io.lcvStall.recvData.data
    //myRam.io.up << bridge.io.tlBus

    //dcache.io.bus <> io.dbus
    dcache.io.bus.nextValid := (
      /*RegNext*/(io.dbus.nextValid)
      //init(io.dbus.nextValid.getZero)
    )
    dcache.io.bus.sendData := (
      /*RegNext*/(io.dbus.sendData)
      //init(io.dbus.sendData.getZero)
    )
    io.dbus.recvData := (
      /*RegNext*/(dcache.io.bus.recvData)
      //init(dcache.io.bus.recvData.getZero)
    )
    io.dbus.ready := (
      /*RegNext*/(dcache.io.bus.ready)
      //init(dcache.io.bus.ready.getZero)
    )
    io.dbusExtraReady.addAttribute(KeepAttribute.keep)
    io.dbusExtraReady := dcache.io.busExtraReady
    io.dbusLdReady := dcache.io.busLdReady

    //myRam.io.up << dcache.io.tlBus
    //myRam.io.up.a << dcache.io.tlBus.a
    myRam.io.up.a <-< dcache.io.tlBus.a
    //myRam.io.up.a.opcode := dcache.io.tlBus.a.opcode
    //myRam.io.up.a.param := dcache.io.tlBus.a.param
    //myRam.io.up.a.source := dcache.io.tlBus.a.source
    //myRam.io.up.a.address := dcache.io.tlBus.a.address.resize(
    //  myRam.io.up.a.address.getWidth
    //)
    //myRam.io.up.a.size := dcache.io.tlBus.a.size
    //myRam.io.up.a.mask := dcache.io.tlBus.a.mask
    //myRam.io.up.a.data := dcache.io.tlBus.a.data
    //myRam.io.up.a.corrupt := dcache.io.tlBus.a.corrupt
    //myRam.io.up.a.debugId := dcache.io.tlBus.a.debugId

    //myRam.io.up.a.valid := dcache.io.tlBus.a.valid
    //dcache.io.tlBus.a.ready := myRam.io.up.a.ready

    //myRam.io.up.a.address.allowOverride
    //myRam.io.up.a.address := (
    //  dcache.io.tlBus.a.address.resized
    //)
    dcache.io.tlBus.d <-< myRam.io.up.d
    //myRam.io.up.a <-/< dcache.io.tlBus.a
    //dcache.io.tlBus.d <-/< myRam.io.up.d
  })

  //val dataRamDepth = dataInitBigInt.size
  //val dataRam = FpgacpuRamSimpleDualPort(
  //  wordType=UInt(cfg.mainWidth bits),
  //  depth=dataRamDepth,
  //  initBigInt=Some(dataInitBigInt),
  //)
  //val rDbusReadyCnt = Reg(UInt(5 bits)) init(0)
  //val rDbusReadyState = Reg(Bool(), init=False)

  //if (fastDbusReady) {
  //  io.dbus.ready := io.dbus.rValid
  //} else {
  //  io.dbus.ready := False
  //  when (io.dbus.rValid) {
  //    when (
  //      //rDbusReadyCnt > 0
  //      !rDbusReadyCnt.msb
  //    ) {
  //      rDbusReadyCnt := rDbusReadyCnt - 1
  //    } otherwise {
  //      io.dbus.ready := True
  //      rDbusReadyState := !rDbusReadyState
  //      when (!rDbusReadyState) {
  //        rDbusReadyCnt := (
  //          //4
  //          2
  //        )
  //      } otherwise {
  //        rDbusReadyCnt := 0
  //      }
  //    }
  //  }
  //}

  ////dataRam.io.rdEn := False
  //dataRam.io.wrEn := False
  //dataRam.io.rdEn := io.dbus.nextValid
  //when (io.dbus.rValid && io.dbus.ready) {
  //}
  //dataRam.io.rdAddr := (
  //  (io.dbus.sendData.addr >> 2).resized
  //)
  //dataRam.io.wrAddr := (
  //  (io.dbus.sendData.addr >> 2).resized
  //)
  //io.dbus.recvData.data := dataRam.io.rdData.asUInt
  //when (io.dbus.sendData.accKind.asBits(1)) {
  //  // TODO: possibly update this to work better?
  //  dataRam.io.wrEn := io.dbus.nextValid
  //  //dataRam.io.wrAddr := (
  //  //  (io.dbus.sendData.addr >> 2).resized
  //  //)
  //}
  //dataRam.io.wrData := io.dbus.sendData.data.asBits
  ////switch (io.dbus.sendData.accKind) {
  ////  is (SnowHouseMemAccessKind.LoadU) {
  ////    //dataRam.io.rdEn := io.dbus.nextValid
  ////    //dataRam.io.rdAddr := (
  ////    //  (io.dbus.sendData.addr >> 2).resized
  ////    //)
  ////    //when (io.dbus.rValid && io.dbus.ready) {
  ////    //  io.dbus.recvData.data := dataRam.io.rdData.asUInt
  ////    //}
  ////  }
  ////  is (SnowHouseMemAccessKind.LoadS) {
  ////    //dataRam.io.rdEn := io.dbus.nextValid
  ////    //dataRam.io.rdAddr := (
  ////    //  (io.dbus.sendData.addr >> 2).resized
  ////    //)
  ////    //when (io.dbus.rValid && io.dbus.ready) {
  ////    //  io.dbus.recvData.data := dataRam.io.rdData.asUInt
  ////    //}
  ////  }
  ////  is (SnowHouseMemAccessKind.Store) {
  ////    // TODO: possibly update this to work better?
  ////    dataRam.io.wrEn := io.dbus.nextValid
  ////    //dataRam.io.wrAddr := (
  ////    //  (io.dbus.sendData.addr >> 2).resized
  ////    //)
  ////    dataRam.io.wrData := io.dbus.sendData.data.asBits
  ////  }
  ////}
}

case class SnowHouseLcvBusInstrDataSharedRamIo(
  cfg: SnowHouseConfig,
) extends Bundle {
  //--------
  require(cfg.useLcvInstrBus)
  require(cfg.useLcvDataBus)
  //--------
  val lcvIbus = slave(LcvBusIo(
    cfg=cfg.subCfg.lcvIbusEtcCfg.loBusCfg,
  ))
  val lcvDbus = slave(LcvBusIo(
    cfg=cfg.subCfg.lcvDbusEtcCfg.loBusCfg,
  ))
  //--------
}
case class SnowHouseLcvBusInstrDataSharedRam(
  cfg: SnowHouseConfig,
  sharedInitBigInt: Seq[BigInt],
) extends Component {
  //--------
  val io = SnowHouseLcvBusInstrDataSharedRamIo(cfg=cfg)
  //--------
  val depth = sharedInitBigInt.size
  val haveFastLcvBusMem = (
    true
    //false
  )
  val mySharedMemCfg = LcvBusMemConfig(
    busCfg=(
      //if (!haveFastLcvBusMem) (
        LcvBusConfig(
          mainCfg=(
            cfg.subCfg.lcvDbusEtcCfg.hiBusCfg.mainCfg
            //.mkCopyWithAllowingBurst()
            .mkCopyWithoutByteEn(None)
          ),
          cacheCfg=cfg.subCfg.lcvDbusEtcCfg.hiBusCfg.cacheCfg
        )
      //) else (
      //  cfg.subCfg.lcvDbusEtcCfg.loBusCfg
      //)
    ),
    depth=depth,
    initBigInt=Some(sharedInitBigInt),
    arrRamStyleAltera="no_rw_check, M10K",
    arrRamStyleXilinx="block",
  )

  val mySharedMemSlowUnlessBurst = (
    !haveFastLcvBusMem
  ) generate (LcvBusMemSlowUnlessBurst(cfg=mySharedMemCfg))

  val mySharedMemFastWhenBurst = (
    haveFastLcvBusMem
  ) generate (LcvBusMem(cfg=mySharedMemCfg))

  val myArbiter = LcvBusArbiter(
    cfg=LcvBusArbiterConfig(
      busCfg=(
        //cfg.subCfg.lcvDbusEtcCfg.loBusCfg
        mySharedMemCfg.busCfg
      ),
      numHosts=2,
      kind=(
        //LcvBusArbiterKind.RoundRobin
        LcvBusArbiterKind.Priority
      )
    )
  )

  //myArbiter.io.en := True
  myArbiter.io.forceHost := myArbiter.io.forceHost.getZero
  val myDeburster = (
    LcvBusDeburster(cfg=LcvBusDebursterConfig(
      loBusCfg=mySharedMemCfg.busCfg
    ))
  )

  val myLoBus = (
    if (!haveFastLcvBusMem) (
      //if (!haveDebursterForSlowLcvBusMem) (
        mySharedMemSlowUnlessBurst.io.bus
      //) else (
      //  myDeburster.io.loBus
      //)
    ) else (
      mySharedMemFastWhenBurst.io.bus
    )
  )
  //myArbiter.io.hostVec(0) << io.lcvIbus
  //myArbiter.io.hostVec(1) << io.lcvDbus
  val tempHostList = List[LcvBusIo](
    io.lcvDbus,
    io.lcvIbus,
  )
  for (idx <- 0 until tempHostList.size) {
    tempHostList(idx).h2dBus.translateInto(
      myArbiter.io.hostVec(idx).h2dBus
    )(
      dataAssignment=(outp, inp) => {
        outp.mainNonBurstInfo := inp.mainNonBurstInfo
        outp.mainBurstInfo := outp.mainBurstInfo.getZero
      }
    )
    val myTempD2hStm = cloneOf(tempHostList(idx).d2hBus)
    tempHostList(idx).d2hBus << myTempD2hStm
    myArbiter.io.hostVec(idx).d2hBus.translateInto(
      //tempHostList(idx).d2hBus
      myTempD2hStm
    )(
      dataAssignment=(outp, inp) => {
        outp.mainNonBurstInfo := inp.mainNonBurstInfo
      }
    )
  }
  myLoBus << myArbiter.io.dev
  //myLoBus.h2dBus << myArbiter.io.dev.h2dBus
  ////myArbiter.io.dev.d2hBus <-/< myLoBus.d2hBus
  //myArbiter.io.dev.d2hBus << myLoBus.d2hBus

  //myDeburster.io.loBus << myArbiter.io.dev
  //myLoBus << myDeburster.io.hiBus
}

//--------
private[libsnowhouse] case class SnowHouseDbus(
  cfg: SnowHouseConfig,
  inSnowHouseIo: Boolean,
) extends Bundle {
  val nextValid = Bool()
  val ready = Bool()
  val sendData = BusHostPayload(cfg=cfg, isIbus=false)
  val recvData = BusDevPayload(cfg=cfg, isIbus=false)

  if (inSnowHouseIo) {
    out(nextValid)
    in(ready)
    out(sendData)
    in(recvData)
  }
  def >>(
    that: LcvStallIo[BusHostPayload, BusDevPayload]
  ): Unit = {
    //require(inSnowHouseIo)
    that.nextValid := this.nextValid
    this.ready := that.ready
    //that.sendData := this.sendData
    //this.recvData := that.recvData
    that.sendData.nonSrc := this.sendData.nonSrc
    if (
      that.sendData.src != null
      && this.sendData.src != null
    ) {
      that.sendData.src := this.sendData.src
    }
    this.recvData.word := that.recvData.word
    if (
      that.recvData.src != null
      && this.recvData.src != null
    ) {
      that.recvData.src := this.recvData.src
    }
  }
  def <<(
    that: LcvStallIo[BusHostPayload, BusDevPayload],
  ): Unit = {
    //require(inSnowHouseIo)
    this.nextValid := that.nextValid
    that.ready := this.ready
    //this.sendData := that.sendData
    //that.recvData := this.recvData
    this.sendData.nonSrc := that.sendData.nonSrc
    if (
      this.sendData.src != null
      && that.sendData.src != null
    ) {
      this.sendData.src := that.sendData.src
    }
    that.recvData.word := this.recvData.word
    if (
      this.recvData.src != null
      && that.recvData.src != null
    ) {
      this.recvData.src := that.recvData.src
    }
  }
}

private[libsnowhouse] case class SnowHouseDbusIo(
  cfg: SnowHouseConfig,
  inSnowHouseIo: Boolean=false,
) extends Bundle {
  //val dbus = (
  //  new LcvStallIo[BusHostPayload, BusDevPayload](
  //    sendPayloadType=Some(BusHostPayload(cfg=cfg, isIbus=false)),
  //    recvPayloadType=Some(BusDevPayload(cfg=cfg, isIbus=false)),
  //  )
  //)
  val dbus = SnowHouseDbus(
    cfg=cfg,
    inSnowHouseIo=(
      !cfg.useLcvDataBus
      && inSnowHouseIo
    ),
  )

  val dbusExtraReady = (
    Vec.fill(cfg.lowerMyFanoutMain)(
      Bool()
    )
  )
  val dbusLdReady = Bool()
  val myUpFireIshCond = (
    cfg.useLcvDataBus
  ) generate (
    Bool()
  )
  val myUpFireIshUpdateSrcCond = (
    cfg.useLcvDataBus
  ) generate (
    Bool()
  )
  val myDbusExtraValid = (
    cfg.useLcvDataBus
  ) generate (
    Bool()
  )
  if (
    !cfg.useLcvDataBus
    && inSnowHouseIo
  ) {
    //master(dbus)
    //out(dcacheHaveHazard)

    in(dbusExtraReady)
    in(dbusLdReady)
  }
}

case class SnowHousePerfCnt(
  cfg: SnowHouseConfig
) extends Bundle {
  require(
    cfg.optForFmax
  )

  val stallCnt = UInt(64 bits)
}

case class SnowHousePerfCntList(
  cfg: SnowHouseConfig
) extends Bundle {
  require(
    cfg.optForFmax
  )
  val myPsIfDownCnt = SnowHousePerfCnt(cfg=cfg)
  val myPsIdUpCnt = SnowHousePerfCnt(cfg=cfg)
  val myPsRegRenameUpCnt = (
    cfg.optRegRename
  ) generate (
    SnowHousePerfCnt(cfg=cfg)
  )
  val myPsScoreboardCheckFrontUpCnt = (
    cfg.optScoreboard
  ) generate (
    SnowHousePerfCnt(cfg=cfg)
  )
  val myPsPreFwdUpCnt = SnowHousePerfCnt(cfg=cfg)
  val myPsScoreboardCheckBackUpCnt = (
    cfg.optScoreboard
  ) generate (
    SnowHousePerfCnt(cfg=cfg)
  )
  val myPsExUpCnt = SnowHousePerfCnt(cfg=cfg)
  val myPsWbUpCnt = SnowHousePerfCnt(cfg=cfg)
  val myPsWbRegFileWrPulseCnt = SnowHousePerfCnt(cfg=cfg)
  val myPsWbScoreboardCommitCnt = (
    cfg.optScoreboard
  ) generate (
    SnowHousePerfCnt(cfg=cfg)
  )
  val myPsWbScoreboardBubbleRetireCnt = (
    cfg.optScoreboard
  ) generate (
    SnowHousePerfCnt(cfg=cfg)
  )
  //val myRegFileWrPulseCnt = SnowHousePerfCnt(cfg=cfg)
}

case class SnowHouseDebugInfo(
  cfg: SnowHouseConfig
) extends Bundle {
  val regFileWriteData = (
    cfg.exposeRegFileWriteDataToIo
  ) generate (
    UInt(cfg.mainWidth bits)
  )
  val regFileWriteAddr = (
    cfg.exposeRegFileWriteAddrToIo
  ) generate (
    UInt(log2Up(cfg.regFileCfg.wordCountArr(0)) bits)
  )
  val regFileWriteEnable = (
    cfg.exposeRegFileWriteEnableToIo
  ) generate (
    Bool()
  )
  val laggingRegPcAtRegFileWrite = (
    cfg.dbgExposeExtrasAtRegFileWrite
  ) generate (
    UInt(cfg.mainWidth bits)
  )
  val myPsIdBubbleAtRegFileWrite = (
    cfg.dbgExposeExtrasAtRegFileWrite
  ) generate (
    Bool()
  )
  val shouldIgnoreInstrAtRegFileWrite = (
    cfg.dbgExposeExtrasAtRegFileWrite
  ) generate (
    Bool()
  )
  val encInstrAtRegFileWrite = (
    cfg.dbgExposeExtrasAtRegFileWrite
  ) generate (
    UInt(cfg.instrMainWidth bits)
  )
  val immAtRegFileWrite = (
    cfg.dbgExposeExtrasAtRegFileWrite
  ) generate (
    UInt(cfg.mainWidth bits)
  )
  val rdMemWordAtRegFileWrite = (
    cfg.dbgExposeExtrasAtRegFileWrite
  ) generate (
    Vec.fill(cfg.maxNumGprsPerInstr - 1)(
      UInt(cfg.mainWidth bits)
    )
  )
  val gprIdxVecAtRegFileWrite = (
    cfg.dbgExposeExtrasAtRegFileWrite
  ) generate (
    Vec.fill(cfg.maxNumGprsPerInstr)(
      UInt(log2Up(cfg.numGprs) bits)
    )
  )
  val reorderBufIdx = (
    cfg.optScoreboard
  ) generate (
    UInt(cfg.optScoreboardReorderBufWidth bits)
  )
  //val instrIsPre = (
  //  cfg.dbgExposeExtrasAtRegFileWrite
  //) generate (
  //  Flow(UInt(cfg.mainWidth bits))
  //)
  val myStallCntPsIf = (
    cfg.optForFmax
  )
}
case class SnowHouseIo(
  cfg: SnowHouseConfig
) extends Bundle {
  val myHaveIrqIdsIra = (
    cfg.myHaveIrqIdsIra
  )
  //val irqValid = (
  //  myHaveIrqIdsIra
  //) generate (
  //  in(Bool())
  //)
  //val idsIraIgnt = (
  //  myHaveIrqIdsIra
  //) generate (
  //  out(Bool())
  //)
  val idsIraIrq = (
    myHaveIrqIdsIra
  ) generate (
    slave(new LcvStallIo[Bool, Bool](
      sendPayloadType=None,
      recvPayloadType=None,
    ))
  )

  val perfCntList = (
    cfg.optForFmax
  ) generate (
    out(SnowHousePerfCntList(cfg=cfg))
  )

  val dbgInfo = (
    cfg.exposeRegFileWriteDataToIo
    || cfg.exposeRegFileWriteAddrToIo
    || cfg.exposeRegFileWriteEnableToIo
    || cfg.dbgExposeExtrasAtRegFileWrite
  ) generate (
    out(SnowHouseDebugInfo(cfg=cfg))
  )
  def regFileWriteData = (
    dbgInfo.regFileWriteData
  )
  def regFileWriteAddr = (
    dbgInfo.regFileWriteAddr
  )
  def regFileWriteEnable = (
    dbgInfo.regFileWriteEnable
  )
  def laggingRegPcAtRegFileWrite = (
    dbgInfo.laggingRegPcAtRegFileWrite
  )
  def shouldIgnoreInstrAtRegFileWrite = (
    dbgInfo.shouldIgnoreInstrAtRegFileWrite
  )
  def myPsIdBubbleAtRegFileWrite = (
    dbgInfo.myPsIdBubbleAtRegFileWrite
  )
  def encInstrAtRegFileWrite = (
    dbgInfo.encInstrAtRegFileWrite
  )
  def immAtRegFileWrite = (
    dbgInfo.immAtRegFileWrite
  )
  def rdMemWordAtRegFileWrite = (
    dbgInfo.rdMemWordAtRegFileWrite
  )
  def gprIdxVecAtRegFileWrite = (
    dbgInfo.gprIdxVecAtRegFileWrite
  )

  // instruction bus
  val ibus = (
    !cfg.useLcvInstrBus
  ) generate (
    new LcvStallIo[BusHostPayload, BusDevPayload](
      sendPayloadType=Some(BusHostPayload(cfg=cfg, isIbus=true)),
      recvPayloadType=Some(BusDevPayload(cfg=cfg, isIbus=true)),
    )
  )
  val lcvIbus = (
    cfg.useLcvInstrBus
  ) generate (
    master(LcvBusIo(
      cfg=cfg.subCfg.lcvIbusEtcCfg.loBusCfg,
    ))
  )
  val haveMultiCycleBusVec = (
    //cfg.opInfoMap.find(_._2.select == OpSelect.MultiCycle) != None
    cfg.havePsExStall
  )
  val haveMultiCycleDualBusVec = (
    cfg.havePsWbMultiCycleStall
  )
  val multiCycleBusVec = (
    haveMultiCycleBusVec
  ) generate (
    Vec[LcvStallIo[
      MultiCycleHostPayload,
      MultiCycleDevPayload,
    ]]{
      val tempArr = ArrayBuffer[
        LcvStallIo[
          MultiCycleHostPayload,
          MultiCycleDevPayload,
        ]
      ]()
      for (
        //((_, opInfo), idx) <- cfg.multiCycleOpInfoMap.view.zipWithIndex
        (group, _) <- cfg.multiCycleOpInfoMap.view
      ) {
        //assert(
        //  opInfo.select == OpSelect.MultiCycle
        //)
        //if (opInfo.select == OpSelect.MultiCycle) {
          tempArr += new LcvStallIo(
            sendPayloadType=(
              Some(MultiCycleHostPayload(
                cfg=cfg,
                group=group,
                //opInfo=opInfo
                //maxSrcArrSize=(
                //  cfg.
                //)
              ))
            ),
            recvPayloadType=(
              Some(MultiCycleDevPayload(
                cfg=cfg,
                group=group,
                //opInfo=opInfo
              ))
            ),
          )
        //}
      }
      tempArr
    }
  )
  val myDbusIo = (
    !cfg.useLcvDataBus
  ) generate (
    SnowHouseDbusIo(
      cfg=cfg,
      inSnowHouseIo=true,
    )
  )
  def dbus = myDbusIo.dbus
  def dbusExtraReady = myDbusIo.dbusExtraReady
  def dbusLdReady = myDbusIo.dbusLdReady
  val lcvDbus = (
    cfg.useLcvDataBus
  ) generate (
    master(LcvBusIo(
      cfg=cfg.subCfg.lcvDbusEtcCfg.loBusCfg,
    ))
  )
  //val dcacheHaveHazard = Bool()
  if (!cfg.useLcvInstrBus) {
    master(ibus)
  }
  if (haveMultiCycleBusVec) {
    for (idx <- 0 until multiCycleBusVec.size) {
      master(multiCycleBusVec(idx))
    }
  }
  val multiCycleH2dBusVec = (
    haveMultiCycleDualBusVec
  ) generate (
    Vec[Stream[
      MultiCycleHostPayload
    ]]{
      val tempArr = ArrayBuffer[
        Stream[
          MultiCycleHostPayload
        ]
      ]()
      for (
        (group, _) <- cfg.multiCycleOpInfoMap.view
      ) {
        tempArr += Stream(
          MultiCycleHostPayload(
            cfg=cfg,
            group=group,
          )
        )
      }
      tempArr
    }
  )
  val multiCycleD2hBusVec = (
    haveMultiCycleDualBusVec
  ) generate (
    Vec[Stream[
      MultiCycleDevPayload
    ]]{
      val tempArr = ArrayBuffer[
        Stream[
          MultiCycleDevPayload
        ]
      ]()
      for (
        (group, _) <- cfg.multiCycleOpInfoMap.view
      ) {
        tempArr += Stream(
          MultiCycleDevPayload(
            cfg=cfg,
            group=group,
          )
        )
      }
      tempArr
    }
  )
  if (haveMultiCycleDualBusVec) {
    for (idx <- 0 until multiCycleH2dBusVec.size) {
      master(multiCycleH2dBusVec(idx))
    }
    for (idx <- 0 until multiCycleD2hBusVec.size) {
      slave(multiCycleD2hBusVec(idx))
    }
  }
}
private[libsnowhouse] case class SnowHouseNotForFmax
//[
//  PipeStageInstrDecode <: SnowHousePipeStageInstrDecode
//]
(
  //gprWordType: HardType[GprWordT],
  cfg: SnowHouseConfig,
) extends Component {
  //--------
  require(
    !cfg.optForFmax
  )
  val io = SnowHouseIo(cfg=cfg)
  //if (io.haveMultiCycleBusVec) {
  //  io.multiCycleBusVec.foreach(multiCycleBus => {
  //    multiCycleBus.sendData.srcVec.foreach(src => {
  //      src := (
  //        RegNext(
  //          next=src,
  //          init=src.getZero,
  //        )
  //      )
  //    })
  //  })
  //}
  //--------
  //val psIdHaltIt = Bool()
  val psExSetPc = (
    /*KeepAttribute*/(
      /*Stream*/Flow(SnowHousePsExSetPcPayload(cfg=cfg))
    )
    .setName(s"SnowHouse_psExSetPc")
  )
  //val myDbus = (
  //  if (!cfg.useLcvDataBus) (
  //    io.dbus
  //  ) else (
  //    new LcvStallIo[BusHostPayload, BusDevPayload](
  //      sendPayloadType=Some(BusHostPayload(cfg=cfg, isIbus=false)),
  //      recvPayloadType=Some(BusDevPayload(cfg=cfg, isIbus=false)),
  //    )
  //  )
  //)
  //val psMemStallHost = (
  //  cfg.mkLcvStallHost(
  //    stallIo=Some(
  //      //myDbus
  //      if (!cfg.useLcvDataBus) (
  //        io.dbus
  //      ) else (
  //        new LcvStallIo[BusHostPayload, BusDevPayload](
  //          sendPayloadType=Some(BusHostPayload(cfg=cfg, isIbus=false)),
  //          recvPayloadType=Some(BusDevPayload(cfg=cfg, isIbus=false)),
  //        )
  //      )
  //    ),
  //  )
  //)
  //val myDbusExtraReady = (
  //  if (!cfg.useLcvDataBus) (
  //    io.dbusExtraReady
  //  ) else (
  //    Vec.fill(cfg.lowerMyFanoutMain)(
  //      Bool()
  //    )
  //  )
  //)
  //val myDbusLdReady = (
  //  if (!cfg.useLcvDataBus) (
  //    io.dbusLdReady
  //  ) else (
  //    Bool()
  //  )
  //)
  val myDbusIo = SnowHouseDbusIo(cfg=cfg)
  if (!cfg.useLcvDataBus) {
    //io.myDbusIo <> myDbusIo
    //io.myDbusIo.nextValid := myDbus
    io.myDbusIo <> myDbusIo
  }
  val myLcvDbusArea = (
    cfg.useLcvDataBus
  ) generate (new Area {
    //val myBridge = SnowHouseDbusToLcvDbusBridge(cfg=cfg)
    //val myBridgeCtrl = SnowHouseBusBridgeCtrl(
    //  cfg=cfg,
    //  isIbus=false,
    //)
    //io.lcvDbus <> myBridge.io.lcvBus
    //myBridgeCtrl.io.bridgeBus <> myBridge.io.bus
    //myBridgeCtrl.io.bridgeH2dPushDelay := myBridge.io.h2dPushDelay
    //myBridgeCtrl.io.myUpFireIshCond := myDbusIo.myUpFireIshCond
    //myBridgeCtrl.io.myUpFireIshUpdateSrcCond := (
    //  myDbusIo.myUpFireIshUpdateSrcCond
    //)
    //myBridgeCtrl.io.cpuDbusExtraValid := myDbusIo.myDbusExtraValid
    //myDbusIo.dbus >> myBridgeCtrl.io.cpuBus
    ////myBridgeCtrl.io.cpuBus := myDbusIo.dbus.nextValid
  })

  //val pcChangeState = (
  //  Bool()
  //  //UInt(
  //  //  SnowHouseShouldIgnoreInstrState().asBits.getWidth bits
  //  //)
  //)
  //val shouldIgnoreInstr = Bool()
  //val psMemToEarlierStallRequest = Bool()
  val psWbToEarlierStallRequest = Bool()
  //--------
  val myModMemWord = SInt(cfg.mainWidth bits)
  //val psIdFoundBubble = Bool()
  //val psIdPostFoundBubble = Bool()
  val linkArr = PipeHelper.mkLinkArr()
  cfg.regFileCfg.linkArr = Some(linkArr)
  val regFile = new PipeRegFile[
    UInt,
    Bool,
    SnowHousePipePayload,
    PipeRegFileDualRdTypeDisabled[UInt, Bool],
  ](
    cfg=cfg.regFileCfg,
    modType=SnowHousePipePayload(cfg=cfg),
    dualRdType=PipeRegFileDualRdTypeDisabled[UInt, Bool](),
  )(
    doModInFrontFunc=Some(
      (
        outp,
        inp,
        cFront,
        //ydx,
      ) => new Area {
        //if (myHaveS2mIf) {
          val myPipeStagePreFwd = (
            SnowHousePipeStagePreFwd(
              cfg=cfg,
              outp=outp,
              inp=inp,
              //link=cFront,
              upIsValid=cFront.up.isValid,
              upIsFiring=cFront.up.isFiring,
              psExSetPc=psExSetPc,
              //myBranchMispredictEtc=False,
              forFmaxRegFileWrPulseArr=null
            )
          )
          //cfg.myPrePsExSetBranchPredictionStuff(
          //  outp=outp,
          //  inp=inp,
          //  link=cFront,
          //)
        //}
      }
    ),
    doModInMid0FrontFunc=Some(
      //(
      //  doModInMid0FrontParams,
      //  myOtherRegFile,
      //) => 
      mkPipeStageExecute
      //(
      //  doModInMid0FrontParams=doModInMid0FrontParams,
      //  myRegFile=myOtherRegFile,
      //)
    ),
    doModInBackEtcFunc=(
      if (!cfg.useLcvDataBus) (
        None
      ) else (
        Some(mkPipeStageWriteBack)
      )
    )
  )
  //--------
  val pIf = Payload(SnowHousePipePayload(cfg=cfg))

  val cIf = CtrlLink(
    up={
      val node = Node()
      node.setName("cIf_up")
      node
    },
    down={
      val node = Node()
      node.setName("cIf_down")
      node
    }
  )
  linkArr += cIf
  //cIf.up.valid := True
  val sIf = StageLink(
    up={
      cIf.down
    },
    down={
      val node = Node()
      node.setName("sIf_down")
      node
    }
  )
  linkArr += sIf
  def myHaveS2mIf = (
    cfg.myHaveS2mIf
    //cfg.useLcvInstrBus
    //&& cfg.useLcvDataBus
  )
  val s2mIf = (
    myHaveS2mIf
  ) generate (S2MLink(
    up={
      sIf.down
    },
    down={
      val node = Node()
      node.setName("s2mIf_down")
      node
    }
  ))
  if (myHaveS2mIf) {
    linkArr += s2mIf
  }
  val pipeStageIf = SnowHousePipeStageInstrFetch(
    args=SnowHousePipeStageArgs(
      cfg=cfg,
      io=io,
      link=cIf,
      prevPayload=null,
      currPayload=pIf,
      myDbusIo=(
        if (!cfg.useLcvDataBus) (
          myDbusIo
        ) else (
          null.asInstanceOf[SnowHouseDbusIo]
        )
      ),
      regFile=regFile,
    ),
    //psIdHaltIt=psIdHaltIt,
    psExSetPc=psExSetPc,
    lcvIbus=io.lcvIbus,
  )

  val cIfPostLcvIbus = (
    //cfg.useLcvInstrBus
    cfg.myHaveS2mIf
  ) generate (CtrlLink(
    up=(
      //sIf.down
      s2mIf.down
    ),
    down={
      val node = Node()
      node.setName("cIfPostLcvIbus_down")
      node
    }
  ))
  if (
    //cfg.useLcvInstrBus
    cfg.myHaveS2mIf
  ) {
    linkArr += cIfPostLcvIbus
  }
  val sIfPostLcvIbus = (
    //cfg.useLcvInstrBus
    cfg.myHaveS2mIf
  ) generate (StageLink(
    up=cIfPostLcvIbus.down,
    down={
      val node = Node()
      node.setName("sIfPostLcvIbus_down")
      node
    }
  ))
  if (
    //cfg.useLcvInstrBus
    cfg.myHaveS2mIf
  ) {
    linkArr += sIfPostLcvIbus
  }
  val s2mIfPostLcvIbus = (
    cfg.myHaveS2mIf
  ) generate (S2MLink(
    up=sIfPostLcvIbus.down,
    down={
      val node = Node()
      node.setName("s2mIfPostLcvIbus_down")
      node
    }
  ))
  if (cfg.myHaveS2mIf) {
    linkArr += s2mIfPostLcvIbus
  }

  val cId = CtrlLink(
    up={
      if (
        //!cfg.useLcvInstrBus
        !myHaveS2mIf
      ) (
        sIf.down
      ) else ( // if (myHaveS2mIfId)
        //s2mIf.down
        //sIfPostLcvIbus.down
        s2mIfPostLcvIbus.down
      )
      //s2mIf.down
    },
    down={
      //if (!myHaveS2mIf) (
      //  regFile.io.front
      //) else {
        val node = Node()
        node.setName("cId_down")
        node
      //}
    }
  )
  linkArr += cId
  val sId = (
    //myHaveS2mIf
    true
  ) generate (StageLink(
    up=cId.down,
    down={
      val node = Node()
      node.setName("sId_down")
      node
    }
  ))
  if (
    //myHaveS2mIf
    true
  ) {
    linkArr += sId
  }
  val s2mId = (
    //myHaveS2mIf
    true
  ) generate (StageLink(
    up=sId.down,
    down=regFile.io.front,
  ))
  if (
    //myHaveS2mIf
    true
  ) {
    linkArr += s2mId
  }
  //val pId = Payload(SnowHouseRegFileModType(cfg=cfg))
  val pipeStageId = SnowHousePipeStageInstrDecode(
    SnowHousePipeStageArgs(
      cfg=cfg,
      io=io,
      link=cId,
      prevPayload=pIf,
      currPayload=(
        //pId
        regFile.io.frontPayload
      ),
      myDbusIo=(
        if (!cfg.useLcvDataBus) (
          myDbusIo
        ) else (
          null.asInstanceOf[SnowHouseDbusIo]
        )
      ),
      regFile=regFile,
    ),
    //psIdHaltIt=psIdHaltIt,
    psExSetPc=psExSetPc,
    //pcChangeState=pcChangeState,
    //shouldIgnoreInstr=shouldIgnoreInstr,
    doDecodeFunc=cfg.doInstrDecodeFunc,
    //psIdFoundBubble=psIdFoundBubble,
    //myScoreboardCommitStm=null,
    //myScoreboardBubbleRetireStm=null,
    //myScoreboardSavedGprTagVec=null,
    //myScoreboardReorderBufInFlushEtc=null,
    //myScoreboardReorderBufPsIdCanIssue=null,
  )
  //--------
  //val pEx = Payload(SnowHouseRegFileModType(cfg=cfg))
  def mkPipeStageExecute(
    doModInMid0FrontParams: PipeRegFileDoModInMid0FrontFuncParams[
      UInt,
      Bool,
      SnowHousePipePayload,
      PipeRegFileDualRdTypeDisabled[UInt, Bool],
    ],
    //myRegFile: PipeRegFile[
    //  UInt,
    //  Bool,
    //  SnowHousePipePayload,
    //  PipeRegFileDualRdTypeDisabled[UInt, Bool],
    //],
  ): SnowHousePipeStageExecute = SnowHousePipeStageExecute(
    args=SnowHousePipeStageArgs(
      cfg=cfg,
      io=io,
      link=null,
      prevPayload=null,
      currPayload=null,
      myDbusIo=(
        if (!cfg.useLcvDataBus) (
          myDbusIo
        ) else (
          null.asInstanceOf[SnowHouseDbusIo]
        )
      ),
      regFile=null,
    ),
    psExSetPc=psExSetPc,
    //psMemStallHost=psMemStallHost,
    doModInMid0FrontParams=doModInMid0FrontParams,
    //myDbusExtraReady=myDbusExtraReady,
    //myDbusLdReady=myDbusLdReady,
    //pcChangeState=pcChangeState,
    //shouldIgnoreInstr=shouldIgnoreInstr,
    myModMemWord=myModMemWord,
    //prevStageFoundBubble=(
    //  if (!cfg.optTwoCycleRegFileReads) (
    //    psIdFoundBubble
    //  ) else (
    //    psIdPostFoundBubble
    //  )
    //)
    //psMemToEarlierStallRequest=psMemToEarlierStallRequest,
    psWbToEarlierStallRequest=psWbToEarlierStallRequest,
    myLcvDbusH2dStm=(
      if (cfg.useLcvDataBus) (
        io.lcvDbus.h2dBus
      ) else (
        null.asInstanceOf[Stream[LcvBusH2dPayload]]
      )
    ),
    multiCycleBusVec=io.multiCycleBusVec,
    multiCycleH2dBusVec=null,
    idsIraIrq=io.idsIraIrq,
    forFmaxRegFileWrPulseArr=null,
  )
  //--------
  //val pipeStageWb = (
  //  //cfg.optFormal
  //  true
  //) generate (
  //  SnowHousePipeStageWriteBack(
  //    args=SnowHousePipeStageArgs(
  //      cfg=cfg,
  //      io=io,
  //      link=null,
  //      prevPayload=null,
  //      currPayload=null,
  //      regFile=regFile,
  //    ),
  //  )
  //)
  val cMem = (
    CtrlLink(
      up=regFile.io.modFront,
      down={
        val temp = Node()
        temp.setName(s"cMem_down")
        temp
      },
    )
  )
  linkArr += cMem
  //val pMem = regFile.io.modFrontAfterPayload
  val pMem = (
    //if (!cfg.useLcvDataBus) (
      regFile.io.modBackPayload
    //) else (
    //  Payload(SnowHousePipePayload(cfg=cfg))
    //)
  )
  val pipeStageMem = (
    SnowHousePipeStageMem(
      args=SnowHousePipeStageArgs(
        cfg=cfg,
        io=io,
        link=cMem,
        prevPayload=(
          //null
          regFile.io.modFrontAfterPayload
        ),
        currPayload=(
          pMem
        ),
        myDbusIo=(
          if (!cfg.useLcvDataBus) (
            myDbusIo
          ) else (
            null.asInstanceOf[SnowHouseDbusIo]
          )
        ),
        regFile=regFile,
      ),
      //psWb=(
      //  //pipeStageWb
      //  null
      //),
      //psMemStallHost=psMemStallHost,
      //myDbusExtraReady=myDbusExtraReady,
      //myDbusLdReady=myDbusLdReady,
      myModMemWord=myModMemWord,
      //psMemToEarlierStallRequest=psMemToEarlierStallRequest,
      psWbToEarlierStallRequest=psWbToEarlierStallRequest,
    )
  )

  def mkPipeStageWriteBack(
    doModInBackEtcParams: PipeRegFileDoModInBackEtcFuncParams[
      UInt,
      Bool,
      SnowHousePipePayload,
      PipeRegFileDualRdTypeDisabled[UInt, Bool],
    ],
    //myRegFile: PipeRegFile[
    //  UInt,
    //  Bool,
    //  SnowHousePipePayload,
    //  PipeRegFileDualRdTypeDisabled[UInt, Bool],
    //],
  ): SnowHousePipeStageWriteBack = SnowHousePipeStageWriteBack(
    args=SnowHousePipeStageArgs(
      cfg=cfg,
      io=io,
      link=null,
      prevPayload=null,//pMem,
      currPayload=null,//regFile.io.modBackPayload,
      myDbusIo=(
        if (!cfg.useLcvDataBus) (
          myDbusIo
        ) else (
          null.asInstanceOf[SnowHouseDbusIo]
        )
      ),
      regFile=null,
    ),
    doModInBackEtcParams=doModInBackEtcParams,
    //psMemStallHost=psMemStallHost,
    //myDbusExtraReady=myDbusExtraReady,
    //myDbusLdReady=myDbusLdReady,
    //myModMemWord=myModMemWord,
    psWbToEarlierStallRequest=psWbToEarlierStallRequest,
  )

  //val cWb = (
  //  cfg.useLcvDataBus
  //) generate (
  //  CtrlLink(
  //    up=pipeStageMem.sMem.down,
  //    down={
  //      val temp = Node()
  //      temp.setName(s"cWb_down")
  //      temp
  //    }
  //  )
  //)
  //if (cfg.useLcvDataBus) {
  //  linkArr += cWb
  //}
  //val pipeStageWb = (
  //  cfg.useLcvDataBus
  //) generate (
  //  SnowHousePipeStageWriteBack(
  //    args=SnowHousePipeStageArgs(
  //      cfg=cfg,
  //      io=io,
  //      link=cWb,
  //      prevPayload=pMem,
  //      currPayload=regFile.io.modBackPayload,
  //      myDbusIo=(
  //        if (!cfg.useLcvDataBus) (
  //          myDbusIo
  //        ) else (
  //          null.asInstanceOf[SnowHouseDbusIo]
  //        )
  //      ),
  //      regFile=regFile,
  //    ),
  //    //psMemStallHost=psMemStallHost,
  //    //myDbusExtraReady=myDbusExtraReady,
  //    //myDbusLdReady=myDbusLdReady,
  //    //myModMemWord=myModMemWord,
  //    //psWbToEarlierStallRequest=psWbToEarlierStallRequest,
  //  )
  //)
  if (cfg.exposeRegFileWriteDataToIo) {
    if (
      !cfg.exposeRegFileWriteAddrToIo
      && !cfg.exposeRegFileWriteEnableToIo
    ) {
      io.regFileWriteData := (
        regFile.io.back(regFile.io.modBackPayload).myExt(0).modMemWord
      )
    } else {
      io.regFileWriteData := (
        regFile.mod.back.myWriteData(0)(0)(0)
      )
    }
  }
  if (cfg.exposeRegFileWriteAddrToIo) {
    io.regFileWriteAddr := (
      regFile.mod.back.myWriteAddr(0)(0)(0)
    )
  }
  if (cfg.exposeRegFileWriteEnableToIo) {
    io.regFileWriteEnable := (
      regFile.mod.back.myWriteEnable(0)
    )
  }
  if (cfg.dbgExposeExtrasAtRegFileWrite) {
    io.laggingRegPcAtRegFileWrite := (
      regFile.cBackArea.tempUpMod(2).laggingRegPc.resize(
        io.laggingRegPcAtRegFileWrite.getWidth
      )
    )
    io.shouldIgnoreInstrAtRegFileWrite := (
      regFile.cBackArea.tempUpMod(2).instrCnt.shouldIgnoreInstr.last
      || psWbToEarlierStallRequest
      //|| (
      //  regFile.cBackArea.tempUpMod(2).instrCnt
      //  .dbgUnfinishedMultiCycleOp.last
      //)
    )
    io.myPsIdBubbleAtRegFileWrite := (
      regFile.cBackArea.tempUpMod(2).instrCnt.myPsIdBubble.last
    )
    io.encInstrAtRegFileWrite := (
      regFile.cBackArea.tempUpMod(2).encInstr.payload
    )
    io.immAtRegFileWrite := (
      regFile.cBackArea.tempUpMod(2).imm(0)
    )
    //io.dbusAddrAtRegFileWrite := (
    //  regFile.cBackArea.tempUpMod(2).myExt(0).rdMemWord(0)
    //  + regFile.cBackArea.tempUpMod(2).imm(0)
    //)
    for (idx <- 0 until cfg.maxNumGprsPerInstr) {
      if (idx + 1 != cfg.maxNumGprsPerInstr) {
        io.rdMemWordAtRegFileWrite(idx) := (
          regFile.cBackArea.tempUpMod(2).myExt(0).rdMemWord(idx)
        )
      }
      io.gprIdxVecAtRegFileWrite(idx) := (
        regFile.cBackArea.tempUpMod(2).gprIdxVec(idx)
      )
    }
  }
  regFile.io.back.ready := True
  Builder(linkArr)
  //--------
}

private[libsnowhouse] case class SnowHouseForFmax(
  cfg: SnowHouseConfig
) extends Component {
  require(
    cfg.useLcvInstrBus
  )
  require(
    cfg.useLcvDataBus
  )
  require(
    cfg.optForFmax
  )

  val io = SnowHouseIo(cfg=cfg)

  val psExSetPc = (
    (
      Flow(SnowHousePsExSetPcPayload(cfg=cfg))
    )
    .setName(s"SnowHouse_psExSetPc")
  )
  val psIf = SnowHouseForFmaxPipeStageInstrFetch(cfg=cfg)
  val psId = SnowHouseForFmaxPipeStageInstrDecode(
    cfg=cfg,
    doDecodeFunc=cfg.doInstrDecodeFunc
  )
  //val psScoreboardReadGprs = (
  //  cfg.optScoreboard
  //) generate (
  //  SnowHouseForFmaxPipeStageScoreboardReadGprs(cfg=cfg)
  //)
  val psRegRename = (
    cfg.optRegRename
  ) generate (
    SnowHouseForFmaxPipeStageRegRename(cfg=cfg)
  )

  val psScoreboardCheckFront = (
    cfg.optScoreboard
    //&& cfg.optScoreboardOooIssueWindow == None
  ) generate (
    SnowHouseForFmaxPipeStageScoreboardCheck(
      cfg=cfg,
      isFront=true,
    )
  )
  val psPreFwd = SnowHouseForFmaxPipeStagePreFwd(cfg=cfg)

  val psScoreboardCheckBack = (
    cfg.optScoreboard
    //&& cfg.optScoreboardOooIssueWindow == None
  ) generate (
    SnowHouseForFmaxPipeStageScoreboardCheck(
      cfg=cfg,
      isFront=false,
    )
  )
  //val psNonFwdHandleStall = (
  //  cfg.optScoreboard
  //  && cfg.optScoreboardOooIssueWindow != None // doOooIssue
  //) generate (
  //  SnowHouseForFmaxPipeStageNonFwdHandleStall(
  //    cfg=cfg
  //  )
  //)
  val psEx = SnowHouseForFmaxPipeStageExecute(cfg=cfg)
  val psWb = SnowHouseForFmaxPipeStageWriteBack(cfg=cfg)

  io.perfCntList.setAsReg() init(io.perfCntList.getZero)

  if (io.perfCntList.myPsIfDownCnt != null) {
    when (!psIf.io.down.fire) {
      io.perfCntList.myPsIfDownCnt.stallCnt := (
        io.perfCntList.myPsIfDownCnt.stallCnt + 1 
      )
    }
  }
  if (io.perfCntList.myPsIdUpCnt != null) {
    when (!psId.io.up.fire) {
      io.perfCntList.myPsIdUpCnt.stallCnt := (
        io.perfCntList.myPsIdUpCnt.stallCnt + 1 
      )
    }
  }
  if (io.perfCntList.myPsRegRenameUpCnt != null) {
    when (!psRegRename.io.up.fire) {
      io.perfCntList.myPsRegRenameUpCnt.stallCnt := (
        io.perfCntList.myPsRegRenameUpCnt.stallCnt + 1 
      )
    }
  }
  if (io.perfCntList.myPsScoreboardCheckFrontUpCnt != null) {
    when (!psScoreboardCheckFront.io.up.fire) {
      io.perfCntList.myPsScoreboardCheckFrontUpCnt.stallCnt := (
        io.perfCntList.myPsScoreboardCheckFrontUpCnt.stallCnt + 1 
      )
    }
  }
  if (io.perfCntList.myPsPreFwdUpCnt != null) {
    when (!psPreFwd.io.up.fire) {
      io.perfCntList.myPsPreFwdUpCnt.stallCnt := (
        io.perfCntList.myPsPreFwdUpCnt.stallCnt + 1 
      )
    }
  }
  if (io.perfCntList.myPsScoreboardCheckBackUpCnt != null) {
    when (!psScoreboardCheckBack.io.up.fire) {
      io.perfCntList.myPsScoreboardCheckBackUpCnt.stallCnt := (
        io.perfCntList.myPsScoreboardCheckBackUpCnt.stallCnt + 1 
      )
    }
  }
  if (io.perfCntList.myPsExUpCnt != null) {
    when (!psEx.io.up.fire) {
      io.perfCntList.myPsExUpCnt.stallCnt := (
        io.perfCntList.myPsExUpCnt.stallCnt + 1 
      )
    }
  }

  if (io.perfCntList.myPsWbUpCnt != null) {
    when (!psWb.io.up.fire) {
      io.perfCntList.myPsWbUpCnt.stallCnt := (
        io.perfCntList.myPsWbUpCnt.stallCnt + 1 
      )
    }
  }

  if (io.perfCntList.myPsWbRegFileWrPulseCnt != null) {
    when (!psWb.io.commitEtc.myRegFileWrPulse.fire) {
      io.perfCntList.myPsWbRegFileWrPulseCnt.stallCnt := (
        io.perfCntList.myPsWbRegFileWrPulseCnt.stallCnt + 1 
      )
    }
  }
  if (io.perfCntList.myPsWbScoreboardCommitCnt != null) {
    when (!psWb.io.commitEtc.scoreboardCommit.fire) {
      io.perfCntList.myPsWbScoreboardCommitCnt.stallCnt := (
        io.perfCntList.myPsWbScoreboardCommitCnt.stallCnt + 1 
      )
    }
  }
  if (io.perfCntList.myPsWbScoreboardBubbleRetireCnt != null) {
    when (!psWb.io.commitEtc.scoreboardBubbleRetire.fire) {
      io.perfCntList.myPsWbScoreboardBubbleRetireCnt.stallCnt := (
        io.perfCntList.myPsWbScoreboardBubbleRetireCnt.stallCnt + 1 
      )
    }
  }
  //--------

  //psId.io.up <-/< psIf.io.down // extra pipeline stage for fmax
  if (cfg.optScoreboard) {
    //psScoreboardCheck.io.up << psId.io.down
    //psScoreboardReadGprs.io.up << psScoreboardCheck.io.down

    ////psId.io.myScoreboardReadGprsPayload := (
    ////  psScoreboardReadGprs.io.readGprsPayload
    ////)
    ////psScoreboardReadGprs.io.readGprsReady := (
    ////  psId.io.myScoreboardReadGprsReady
    ////)
    //psScoreboardCheck.io.myScoreboardReadGprs << (
    //  psScoreboardReadGprs.io.readGprs
    //)
    //psPreFwd.io.up << psScoreboardReadGprs.io.down
    //psScoreboardCheck.io.up <-/< psId.io.down

    if (cfg.optRegRename) {
      psRegRename.io.up << psId.io.down
      psScoreboardCheckFront.io.up << psRegRename.io.down
    } else {
      psScoreboardCheckFront.io.up << psId.io.down
    }
    psPreFwd.io.up << psScoreboardCheckFront.io.down
  } else {
    psPreFwd.io.up <-/< psId.io.down
  }
  psId.io.up << psIf.io.down

  //val myPsIfDownFifo = (
  //  // tiny FIFO to allow "capturing" the output of `psIf` for the purposes
  //  // of solving the issue of `lcvIbus` sometimes not driving
  //  // `psIf.io.down.valid`

  //  StreamFifo(
  //    dataType=cloneOf(psIf.io.down.payload),
  //    depth=2,
  //    latency=2,
  //    forFMax=true,
  //  )
  //)

  //myPsIfDownFifo.io.push << psIf.io.down
  //psId.io.up << myPsIfDownFifo.io.pop 

  //psPreFwd.io.up << psId.io.down
  //psEx.io.up << psPreFwd.io.down

  //--------
  val myRegFile = new ArrayBuffer[WrPulseRdPipeRam[
    SnowHousePipePayload,
    UInt,
  ]]()
  for (idx <- 0 until cfg.regFileCfg.modRdPortCnt) {
    myRegFile += WrPulseRdPipeRam(
      cfg=WrPulseRdPipeRamConfig(
        modType=SnowHousePipePayload(cfg=cfg),
        wordType=UInt(cfg.mainWidth bits),
        wordCount=(
          //cfg.regFileCfg.wordCountArr(0)
          cfg.numRenamedGprs
        ),
        setWordFunc=(
          outp: SnowHousePipePayload,
          inp: SnowHousePipePayload,
          rdMemWord: UInt,
          upIsFiring: Bool,
          myExternalInpCond: Bool,
          wrPulseVec: Vec[Flow[
            PipeSimpleDualPortMemDrivePayload[UInt]
          ]],
        ) => {
          outp := inp
          outp.myExt(0).rdMemWord(idx).allowOverride
          //outp.myExt(0).rdMemWord(idx) := rdMemWord
          //when (
          //  RegNext(
          //    myExternalInpCond,
          //    init=False
          //  )
          //) {
            outp.myExt(0).rdMemWord(idx) := (
              rdMemWord
            )
          //}
          //val stickyWrPulse = cloneOf(wrPulse)
          //stickyWrPulse := RegNext(
          //  stickyWrPulse, init=stickyWrPulse.getZero
          //)
          //when (
          //  wrPulse.fire
          //  && outp.gprIdxVec(idx) === wrPulse.addr
          //) {
          //  stickyWrPulse
          //}

          //if (
          //  cfg.haveZeroReg != None
          //  && cfg.optRegRename
          //) {
          //  when (outp.gprIsZeroVec.last(idx)) {
          //    outp.myExt(0).rdMemWord(idx) := 0x0
          //  }
          //}
        },
        optRdLatency=(
          //2
          1
          //0
        ),
        optWrHistLength=(
          1
        ),
        optWrFwd=(
          true
        ),
        initBigInt=Some({
          val myArr = new ArrayBuffer[BigInt]()
          myArr ++= Array.fill(
            //cfg.regFileCfg.wordCountArr(0)
            cfg.numRenamedGprs
          )(BigInt(0))
          Array(myArr.toSeq)
        }),
        arrRamStyleAltera=cfg.regFileCfg.memRamStyleAltera,
        arrRamStyleXilinx=cfg.regFileCfg.memRamStyleXilinx,
        arrRwAddrCollisionXilinx="",
      )
    )
    myRegFile.last.io.myExternalInpCond := (
      myRegFile.last.io.rdAddrPipe.fire//valid //False//psExSetPc.fire
    )
  }
  val myRegFileRdAddrPipeFrontVec = Vec.fill(2)(
    cloneOf(myRegFile.head.io.rdAddrPipe)
  )
  psPreFwd.io.down.translateInto(myRegFileRdAddrPipeFrontVec.head)(
    dataAssignment=(outp, inp) => {
      outp.data := inp
    }
  )
  //myRegFileRdAddrPipeFrontVec.last <-/< myRegFileRdAddrPipeFrontVec.head
  myRegFileRdAddrPipeFrontVec.last << myRegFileRdAddrPipeFrontVec.head

  val myRegFileRdAddrPipeFork = StreamFork(
    input=myRegFileRdAddrPipeFrontVec.last,
    portCount=myRegFile.size,
    synchronous=true,
  )

  for (idx <- 0 until myRegFile.size) {
    myRegFileRdAddrPipeFork(idx).translateInto(
      myRegFile(idx).io.rdAddrPipe
    )(
      dataAssignment=(outp, inp) => {
        outp.data := inp.data
        outp.addr := (
          if (cfg.optRegRename) (
            inp.data.renamedGprIdxVec(idx)
          ) else (
            inp.data.gprIdxVec(idx)
          )
        )
      }
    )
  }

  val myRegFileRdDataPipeJoin = StreamJoin.vec(
    sources=myRegFile.map(item => item.io.rdDataPipe)
  )

  val myRegFileRdDataPipeLast = Stream(SnowHousePipePayload(cfg=cfg))
  myRegFileRdDataPipeJoin.translateInto(
    myRegFileRdDataPipeLast
  )(
    dataAssignment=(outp, inp) => {
      outp := inp.head
      outp.myExt(0).rdMemWord.allowOverride
      for (idx <- 0 until inp.size) {
        outp.myExt(0).rdMemWord(idx) := (
          inp(idx).myExt(0).rdMemWord(idx)
        )
      }
    }
  )
  //psPreFwd.io.up << myRegFileRdDataPipeLast
  //psEx.io.up << psPreFwd.io.down

  if (psScoreboardCheckBack != null) {
    psScoreboardCheckBack.io.up << myRegFileRdDataPipeLast
    psEx.io.up << psScoreboardCheckBack.io.down
  } else {
    psEx.io.up << myRegFileRdDataPipeLast
  }
  val myPostExPreWbStmVec = (
    //cfg.optForFmaxPsExFwdSize > 0
    cfg.optForFmax
    && (
      cfg.optForFmaxCfg.get.numPostExPreWbPipeStages > 0
    )
  ) generate (
    Vec.fill(
      //cfg.optForFmaxPsExFwdSize
      cfg.optForFmaxCfg.get.numPostExPreWbPipeStages
    )(
      Stream(SnowHousePipePayload(cfg=cfg))
    )
  )
  if (
    //cfg.optForFmaxPsExFwdSize > 0
    myPostExPreWbStmVec != null
  ) {
    for (idx <- 0 until myPostExPreWbStmVec.size) {
      //if (cfg.optScoreboard) {
      //  if (idx == 0) {
      //    myPostExPreWbStmVec(idx) <-/< psEx.io.down
      //  } //else 
      //  //if (idx + 1 == myPostExPreWbStmVec.size) {
      //  //  psWb.io.up <-< myPostExPreWbStmVec(idx)
      //  //}
      //  else {
      //    myPostExPreWbStmVec(idx) <-/< myPostExPreWbStmVec(idx - 1)
      //  }
      //} else { // if (!cfg.optScoreboard)
        if (idx == 0) {
          myPostExPreWbStmVec(idx) <-< psEx.io.down
          //myPostExPreWbStmVec(idx) << psEx.io.down
        } //else 
        //if (idx + 1 == myPostExPreWbStmVec.size) {
        //  psWb.io.up <-< myPostExPreWbStmVec(idx)
        //}
        else {
          myPostExPreWbStmVec(idx) <-< myPostExPreWbStmVec(idx - 1)
        }
      //}
    }
    psWb.io.up << myPostExPreWbStmVec.last
  } else {
    psWb.io.up << psEx.io.down
  }

  myRegFile.foreach(item => {
    //item.io.wrPulse.valid := False
    //item.io.wrPulse.payload := (
    //  item.io.wrPulse.payload.getZero
    //)
    //item.io.wrPulse := psWb.io.myRegFileWrPulse
    //item.io.wrPulse := psWb.io.commitEtc.myRegFileWrPulse

    //item.io.wrPulse <-< psWb.io.commitEtc.myRegFileWrPulse
    item.io.wrPulse.addr := (
      RegNext(
        psWb.io.commitEtc.myRegFileWrPulse.addr
      )
    )
    item.io.wrPulse.data := (
      RegNext(
        psWb.io.commitEtc.myRegFileWrPulse.data(0)
      )
    )
    item.io.wrPulse.valid := (
      RegNext(
        psWb.io.commitEtc.myRegFileWrPulse.fire,
        init=False
      )
    )

    //item.io.wrPulse << psWb.io.commitEtc.myRegFileWrPulse

    //item.io.wrPulse.valid := psWb.io.commit.fire
    //item.io.wrPulse.payload := (
    //  psWb.io.commit.myRegFileWrPulsePayload
    //)
  })
  //psEx.io.myRegFileWrPulse.valid := psWb.io.commit.fire
  //psEx.io.myRegFileWrPulse.payload := (
  //  psWb.io.commit.myRegFileWrPulsePayload
  //)
  if (cfg.optScoreboard) {
    //psScoreboardCheckFront.io.myRegFileWrPulse <-< (
    //  //psWb.io.commitEtc.myScoreboardFwdRegFileWrPulse
    //  psWb.io.commitEtc.myRegFileWrPulse
    //)
    psScoreboardCheckFront.io.myRegFileWrPulse.valid := (
      False
    )
    psScoreboardCheckFront.io.myRegFileWrPulse.payload := (
      psScoreboardCheckFront.io.myRegFileWrPulse.payload.getZero
    )

    psPreFwd.io.myRegFileWrPulse <-< (
      //psWb.io.commitEtc.myScoreboardFwdRegFileWrPulse
      psWb.io.commitEtc.myRegFileWrPulse
    )

    psScoreboardCheckBack.io.myRegFileWrPulse <-< (
      //psWb.io.commitEtc.myScoreboardFwdRegFileWrPulse
      psWb.io.commitEtc.myRegFileWrPulse
    )

    //if (psNonFwdHandleStall != null) {
    //  psNonFwdHandleStall.io.myRegFileWrPulse <-< (
    //    //psWb.io.commitEtc.myScoreboardFwdRegFileWrPulse
    //    psWb.io.commitEtc.myRegFileWrPulse
    //  )
    //}

    psEx.io.myRegFileWrPulse <-< (
      //psWb.io.commitEtc.myScoreboardFwdRegFileWrPulse
      psWb.io.commitEtc.myRegFileWrPulse
    )
    //psPreFwd.io.myRegFileWrPulse << (
    //  //psWb.io.commitEtc.myScoreboardFwdRegFileWrPulse
    //  psWb.io.commitEtc.myRegFileWrPulse
    //)
    //psEx.io.myRegFileWrPulse << (
    //  //psWb.io.commitEtc.myScoreboardFwdRegFileWrPulse
    //  psWb.io.commitEtc.myRegFileWrPulse
    //)
    psWb.io.myScoreboardSavedGprTagVec <> (
      psScoreboardCheckFront.io.myScoreboardSavedGprTagVec
    )
    //psWb.io.myScoreboardSavedGprTagVec <> (
    //  psScoreboardCheckBack.io.myScoreboardSavedGprTagVec
    //)
  } else {
    psPreFwd.io.myRegFileWrPulse << (
      psWb.io.commitEtc.myRegFileWrPulse
    )
    psEx.io.myRegFileWrPulse << (
      psWb.io.commitEtc.myRegFileWrPulse
    )
  }
  if (cfg.optRegRename) {
    //psRegRename.io.myRegRenameCommit.valid := (
    //  RegNext(
    //    //psWb.io.commitEtc.scoreboardCommmit.fire,
    //    psWb.io.commitEtc.regRenameCommit.fire,
    //    init=False
    //  )
    //)
    //psRegRename.io.myRegRenameCommit.payload := (
    //  RegNext(
    //    //psWb.io.commitEtc.scoreboardCommmit.payload,
    //    psWb.io.commitEtc.regRenameCommit.payload,
    //  )
    //)
    psRegRename.io.myRegRenameCommit <-< (
      psWb.io.commitEtc.regRenameCommit
    )
    psRegRename.io.myScoreboardBubbleRetire.valid := (
      RegNext(
        psWb.io.commitEtc.scoreboardBubbleRetire.fire,
        init=False
      )
    )
    psRegRename.io.myScoreboardBubbleRetire.payload := (
      RegNext(
        psWb.io.commitEtc.scoreboardBubbleRetire.payload,
      )
    )
  }
  if (cfg.optScoreboard) {
    //psScoreboardCheck.io.myScoreboardCommit << (
    //  psWb.io.commitEtc.scoreboardTag
    //)
    psScoreboardCheckFront.io.myScoreboardCommit <-< (
      psWb.io.commitEtc.scoreboardCommit
    )
    psScoreboardCheckFront.io.myScoreboardBubbleRetire <-< (
      psWb.io.commitEtc.scoreboardBubbleRetire
    )

    //psScoreboardCheckBack.io.myScoreboardCommit <-< (
    //  psWb.io.commitEtc.scoreboardCommit
    //)
    //psScoreboardCheckBack.io.myScoreboardBubbleRetire <-< (
    //  psWb.io.commitEtc.scoreboardBubbleRetire
    //)
    psScoreboardCheckBack.io.myScoreboardCommit.valid := (
      RegNext(psWb.io.commitEtc.scoreboardCommit.valid, init=False)
    )
    psScoreboardCheckBack.io.myScoreboardCommit.payload := (
      RegNext(
        psWb.io.commitEtc.scoreboardCommit.payload,
        init=psWb.io.commitEtc.scoreboardCommit.payload.getZero
      )
    )
    psScoreboardCheckBack.io.myScoreboardBubbleRetire.valid := (
      RegNext(psWb.io.commitEtc.scoreboardBubbleRetire.valid, init=False)
    )
    psScoreboardCheckBack.io.myScoreboardBubbleRetire.payload := (
      RegNext(
        psWb.io.commitEtc.scoreboardBubbleRetire.payload,
        init=psWb.io.commitEtc.scoreboardBubbleRetire.payload.getZero
      )
    )

    //psScoreboardCheck.io.myScoreboardCommit << (
    //  psWb.io.commitEtc.scoreboardCommmit
    //)
    //psScoreboardCheck.io.myScoreboardBubbleRetire << (
    //  psWb.io.commitEtc.scoreboardBubbleRetire
    //)
    //psScoreboardCheck.io.myScoreboardReorderBufInFlushEtc <> (
    //  psWb.io.commitEtc.scoreboardReorderBufInFlushEtc
    //)
    //psScoreboardCheck.io.myScoreboardReorderBufPsIdCanIssue <> (
    //  psWb.io.commitEtc.scoreboardReorderBufPsIdCanIssue
    //)
    //psId.io.myScoreboardCommit.valid := psWb.io.commit.fire
    //psId.io.myScoreboardCommit.payload := (
    //  psWb.io.commit.scoreboardTag
    //)
  }
  //--------

  psIf.io.psExSetPc << psExSetPc
  psId.io.psExSetPc << psExSetPc

  if (cfg.optRegRename) {
    psRegRename.io.psExSetPc << psExSetPc
  }
  //if (psNonFwdHandleStall != null) {
  //  psNonFwdHandleStall.io.psExSetPc << psExSetPc
  //}
  if (cfg.optScoreboard) {
    psScoreboardCheckFront.io.psExSetPc << psExSetPc
    psScoreboardCheckBack.io.psExSetPc << psExSetPc
  }

  //if (cfg.optScoreboard) {
  //  psScoreboardCheck.io.myBranchMispredictEtc := psExSetPc.fire
  //  psScoreboardReadGprs.io.myBranchMispredictEtc := psExSetPc.fire
  //}
  //psPreFwd.io.myBranchMispredictEtc := psExSetPc.fire
  psPreFwd.io.psExSetPc << psExSetPc
  psExSetPc << psEx.io.psExSetPc

  if (io.idsIraIrq != null) {
    psEx.io.idsIraIrq <> io.idsIraIrq
  }

  io.lcvIbus << psIf.io.lcvIbus
  io.lcvDbus.h2dBus << psEx.io.myLcvDbusH2dStm
  psWb.io.myLcvDbusD2hStm << io.lcvDbus.d2hBus

  if (cfg.havePsExStall) {
    for (idx <- 0 until cfg.multiCycleOpInfoMap.view.size) {
      io.multiCycleBusVec(idx) <> psEx.io.multiCycleBusVec(idx)
    }
  }
  if (cfg.havePsWbMultiCycleStall) {
    for (idx <- 0 until cfg.multiCycleOpInfoMap.view.size) {
      io.multiCycleH2dBusVec(idx) <> psEx.io.multiCycleH2dBusVec(idx)
      psWb.io.multiCycleD2hBusVec(idx) <> io.multiCycleD2hBusVec(idx)
    }
  }
  if (io.dbgInfo != null) {
    io.dbgInfo := psWb.io.dbgInfo
  }
}

case class SnowHouse(
  cfg: SnowHouseConfig
) extends Component {
  val io = SnowHouseIo(cfg=cfg)

  val notForFmaxArea = (
    !cfg.optForFmax
  ) generate (new Area {
    val snowHouse = SnowHouseNotForFmax(cfg=cfg)
    io <> snowHouse.io
  })

  val forFmaxArea = (
    cfg.optForFmax
  ) generate (new Area {
    val snowHouse = SnowHouseForFmax(cfg=cfg)
    io <> snowHouse.io
  })
}

case class SnowHouseMcDualBusToMcBusBridgeIo(
  cfg: SnowHouseConfig,
) extends Bundle {
  require(
    cfg.havePsWbMultiCycleStall
  )

  //val h2dBus = slave(
  //  Stream(
  //    MultiCycleHostPayload(
  //      cfg=cfg,
  //      group=group,
  //    )
  //  )
  //)
  //val d2hBus = master(
  //  Stream(
  //    MultiCycleDevPayload(
  //      cfg=cfg,
  //      group=group,
  //    )
  //  )
  //)

  //val stallIo = master(
  //  new LcvStallIo[
  //    MultiCycleHostPayload,
  //    MultiCycleDevPayload,
  //  ](
  //    sendPayloadType=(
  //      Some(MultiCycleHostPayload(
  //        cfg=cfg,
  //        group=group,
  //      ))
  //    ),
  //    recvPayloadType=(
  //      Some(MultiCycleDevPayload(
  //        cfg=cfg,
  //        group=group,
  //      ))
  //    ),
  //  )
  //)
  val multiCycleH2dBusVec = (
    Vec[Stream[
      MultiCycleHostPayload
    ]]{
      val tempArr = ArrayBuffer[
        Stream[
          MultiCycleHostPayload
        ]
      ]()
      for (
        (group, _) <- cfg.multiCycleOpInfoMap.view
      ) {
        tempArr += Stream(
          MultiCycleHostPayload(
            cfg=cfg,
            group=group,
          )
        )
      }
      tempArr
    }
  )
  val multiCycleD2hBusVec = (
    Vec[Stream[
      MultiCycleDevPayload
    ]]{
      val tempArr = ArrayBuffer[
        Stream[
          MultiCycleDevPayload
        ]
      ]()
      for (
        (group, _) <- cfg.multiCycleOpInfoMap.view
      ) {
        tempArr += Stream(
          MultiCycleDevPayload(
            cfg=cfg,
            group=group,
          )
        )
      }
      tempArr
    }
  )
  val multiCycleBusVec = (
    Vec[LcvStallIo[
      MultiCycleHostPayload,
      MultiCycleDevPayload,
    ]]{
      val tempArr = ArrayBuffer[
        LcvStallIo[
          MultiCycleHostPayload,
          MultiCycleDevPayload,
        ]
      ]()
      for (
        //((_, opInfo), idx) <- cfg.multiCycleOpInfoMap.view.zipWithIndex
        (group, _) <- cfg.multiCycleOpInfoMap.view
      ) {
        //assert(
        //  opInfo.select == OpSelect.MultiCycle
        //)
        //if (opInfo.select == OpSelect.MultiCycle) {
          tempArr += new LcvStallIo(
            sendPayloadType=(
              Some(MultiCycleHostPayload(
                cfg=cfg,
                group=group,
                //opInfo=opInfo
                //maxSrcArrSize=(
                //  cfg.
                //)
              ))
            ),
            recvPayloadType=(
              Some(MultiCycleDevPayload(
                cfg=cfg,
                group=group,
                //opInfo=opInfo
              ))
            ),
          )
        //}
      }
      tempArr
    }
  )
  for (idx <- 0 until multiCycleH2dBusVec.size) {
    slave(multiCycleH2dBusVec(idx))
  }
  for (idx <- 0 until multiCycleD2hBusVec.size) {
    master(multiCycleD2hBusVec(idx))
  }

  for (idx <- 0 until multiCycleBusVec.size) {
    master(multiCycleBusVec(idx))
  }
}
case class SnowHouseMcDualBusToMcBusBridge(
  cfg: SnowHouseConfig,
) extends Component {
  val io = SnowHouseMcDualBusToMcBusBridgeIo(
    cfg=cfg
  )
  val rStateVec = Vec.fill(
    cfg.multiCycleOpInfoMap.view.size
  )(
    Reg(Bool(), init=False)
  )

  val rSeenStallIoFireVec = Vec.fill(
    cfg.multiCycleOpInfoMap.view.size
  )(
    Reg(Bool(), init=False)
  )
  for (idx <- 0 until cfg.multiCycleOpInfoMap.view.size) {
    def rState = rStateVec(idx)
    def rSeenStallIoFire = rSeenStallIoFireVec(idx)
    def myH2dBus = io.multiCycleH2dBusVec(idx)
    def myD2hBus = io.multiCycleD2hBusVec(idx)
    def stallIo = io.multiCycleBusVec(idx)

    myH2dBus.ready := False
    myD2hBus.valid := (
      RegNext(
        myD2hBus.valid,
        init=myD2hBus.valid.getZero
      )
    )
    myD2hBus.payload := (
      RegNext(
        myD2hBus.payload,
        init=myD2hBus.payload.getZero
      )
    )
    stallIo.nextValid := False
    stallIo.sendData := (
      RegNext(
        stallIo.sendData,
        init=stallIo.sendData.getZero
      )
    )

    when (!rState) {
      myD2hBus.valid := False
      when (myH2dBus.valid) {
        //stallIo.nextValid := True
        stallIo.sendData := myH2dBus.payload
        myH2dBus.ready := True
        rState := True
      }
      rSeenStallIoFire := False
    } otherwise {
      stallIo.nextValid := !rSeenStallIoFire
      when (
        RegNext(
          stallIo.nextValid,
          init=False
        )
        && stallIo.ready
      ) {
        //stallIo.nextValid := False
        rSeenStallIoFire := True
        myD2hBus.payload := stallIo.recvData
        myD2hBus.valid := True
      }
      when (myD2hBus.fire) {
        rState := False
      }
    }
  }
}

//object SnowHouseToVerilog extends App {
//  Config.spinal.generateVerilog(SnowHouse(
//    cfg=SnowHouseConfig(
//      haveZeroReg=Some(0),
//      instrMainWidth=32,
//      shRegFileCfg=SnowHouseRegFileConfig(
//        mainWidth=32,
//        wordCountArr=(
//          Array.fill(1)(16)
//        ),
//        modRdPortCnt=3,
//        pipeName="SnowHouseToVerilog",
//      ),
//      opInfoMap={
//        val opInfoMap = LinkedHashMap[Any, OpInfo]()
//        opInfoMap
//      },
//      //ldKindSet=LinkedHashSet[LoadOpKind](),
//      //stKindSet=LinkedHashSet[StoreOpKind](),
//    )
//  ))
//}

object SnowHouseRam32InitFromBin {
  def apply(
    filename: String,
  ) = {
    var tempArr = new ArrayBuffer[BigInt]()
    val bis = new BufferedInputStream(new FileInputStream(filename))
    val myArr = new ArrayBuffer[Int]()
    Iterator.continually(bis.read())
      .takeWhile(_ != -1)
      .foreach(
        b => {
          myArr += b.toInt
          if (myArr.size == 4) {
            val toAdd = (
              ((myArr(0) & 0xff) << 0)
              | ((myArr(1) & 0xff) << 8)
              | ((myArr(2) & 0xff) << 16)
              | ((myArr(3) & 0xff) << 24)
            )
            tempArr += BigInt(toAdd.toInt)
            myArr.clear() 
          }
        }
      )
    bis.close
    tempArr
  }
}

object SnowHouseRam64InitFromBin {
  def apply(
    filename: String,
  ) = {
    var tempArr = new ArrayBuffer[BigInt]()
    val bis = new BufferedInputStream(new FileInputStream(filename))
    val myArr = new ArrayBuffer[Long]()
    Iterator.continually(bis.read())
      .takeWhile(_ != -1)
      .foreach(
        b => {
          myArr += b.toLong
          if (myArr.size == 8) {
            val toAdd = (
              ((myArr(0) & 0xff).toLong << 0)
              | ((myArr(1) & 0xff).toLong << 8)
              | ((myArr(2) & 0xff).toLong << 16)
              | ((myArr(3) & 0xff).toLong << 24)
              | ((myArr(4) & 0xff).toLong << 32)
              | ((myArr(5) & 0xff).toLong << 40)
              | ((myArr(6) & 0xff).toLong << 48)
              | ((myArr(7) & 0xff).toLong << 56)
            )
            tempArr += BigInt(toAdd.toLong)
            myArr.clear() 
          }
        }
      )
    bis.close

    if (myArr.size == 4) {
      val toAdd = (
        ((myArr(0) & 0xff) << 0)
        | ((myArr(1) & 0xff) << 8)
        | ((myArr(2) & 0xff) << 16)
        | ((myArr(3) & 0xff) << 24)
      )
      tempArr += BigInt(toAdd.toInt)
    }

    tempArr
  }
}
